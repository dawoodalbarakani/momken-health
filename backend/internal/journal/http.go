package journal

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type Entry struct {
	ID          string    `json:"id,omitempty"`
	Category    string    `json:"category"`
	Title       string    `json:"title"`
	Note        string    `json:"note,omitempty"`
	MoodScore   *int      `json:"mood_score,omitempty"`
	EnergyScore *int      `json:"energy_score,omitempty"`
	IsPrivate   bool      `json:"is_private"`
	OccurredAt  time.Time `json:"occurred_at,omitempty"`
	CreatedAt   time.Time `json:"created_at,omitempty"`
}

type Store interface {
	List(context.Context, string, int) ([]Entry, error)
	Create(context.Context, string, Entry) (Entry, error)
	Delete(context.Context, string, string) error
}

type SQLStore struct{ DB *sql.DB }

func (s SQLStore) List(ctx context.Context, patientID string, limit int) ([]Entry, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT id::text,category,title,note,mood_score,energy_score,is_private,occurred_at,created_at FROM momken.patient_journal_entries WHERE patient_id=$1 ORDER BY occurred_at DESC,created_at DESC LIMIT $2`, patientID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	entries := make([]Entry, 0)
	for rows.Next() {
		var e Entry
		var mood, energy sql.NullInt64
		if err := rows.Scan(&e.ID, &e.Category, &e.Title, &e.Note, &mood, &energy, &e.IsPrivate, &e.OccurredAt, &e.CreatedAt); err != nil {
			return nil, err
		}
		if mood.Valid {
			v := int(mood.Int64)
			e.MoodScore = &v
		}
		if energy.Valid {
			v := int(energy.Int64)
			e.EnergyScore = &v
		}
		entries = append(entries, e)
	}
	return entries, rows.Err()
}

func (s SQLStore) Create(ctx context.Context, patientID string, e Entry) (Entry, error) {
	if e.OccurredAt.IsZero() {
		e.OccurredAt = time.Now().UTC()
	}
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return e, err
	}
	defer tx.Rollback()
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_journal_entries(patient_id,category,title,note,mood_score,energy_score,is_private,occurred_at) VALUES($1,$2,$3,$4,$5,$6,$7,$8) RETURNING id::text,created_at`, patientID, e.Category, e.Title, e.Note, e.MoodScore, e.EnergyScore, e.IsPrivate, e.OccurredAt).Scan(&e.ID, &e.CreatedAt)
	if err != nil {
		return e, err
	}
	if !e.IsPrivate {
		_, err = tx.ExecContext(ctx, `INSERT INTO momken.patient_activity_events(patient_id,event_type,entity_type,entity_id,summary_en,summary_ar,metadata) VALUES($1,'created','journal_entry',$2,$3,$4,jsonb_build_object('source','patient_journal_entries','category',$5))`, patientID, e.ID, "Added journal entry: "+e.Title, "إضافة إلى دفتر الحياة: "+e.Title, e.Category)
		if err != nil {
			return e, err
		}
	}
	if err = tx.Commit(); err != nil {
		return e, err
	}
	return e, nil
}

func (s SQLStore) Delete(ctx context.Context, patientID, id string) error {
	result, err := s.DB.ExecContext(ctx, `DELETE FROM momken.patient_journal_entries WHERE patient_id=$1 AND id::text=$2`, patientID, id)
	if err != nil {
		return err
	}
	n, err := result.RowsAffected()
	if err != nil {
		return err
	}
	if n == 0 {
		return sql.ErrNoRows
	}
	return nil
}

type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		respond(w, 401, map[string]string{"error": "unauthorized"})
		return
	}
	path := strings.Trim(strings.TrimPrefix(r.URL.Path, "/v1/patient/journal"), "/")
	if path != "" {
		if r.Method != http.MethodDelete {
			respond(w, 405, map[string]string{"error": "method_not_allowed"})
			return
		}
		if len(path) > 64 || strings.ContainsAny(path, "/\\") {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		err := h.Store.Delete(r.Context(), user.ID, path)
		if errors.Is(err, sql.ErrNoRows) {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		if err != nil {
			respond(w, 500, map[string]string{"error": "journal_delete_failed"})
			return
		}
		respond(w, 200, map[string]string{"status": "deleted"})
		return
	}
	switch r.Method {
	case http.MethodGet:
		entries, err := h.Store.List(r.Context(), user.ID, 100)
		if err != nil {
			respond(w, 500, map[string]string{"error": "journal_load_failed"})
			return
		}
		respond(w, 200, entries)
	case http.MethodPost:
		r.Body = http.MaxBytesReader(w, r.Body, 16*1024)
		defer r.Body.Close()
		decoder := json.NewDecoder(r.Body)
		decoder.DisallowUnknownFields()
		e := Entry{IsPrivate: true}
		if err := decoder.Decode(&e); err != nil {
			respond(w, 400, map[string]string{"error": "invalid_journal_entry"})
			return
		}
		if err := decoder.Decode(&struct{}{}); err != io.EOF {
			respond(w, 400, map[string]string{"error": "invalid_journal_entry"})
			return
		}
		if err := validate(e); err != nil {
			respond(w, 400, map[string]string{"error": err.Error()})
			return
		}
		created, err := h.Store.Create(r.Context(), user.ID, e)
		if err != nil {
			respond(w, 500, map[string]string{"error": "journal_create_failed"})
			return
		}
		respond(w, 201, created)
	default:
		w.Header().Set("Allow", "GET, POST, DELETE")
		respond(w, 405, map[string]string{"error": "method_not_allowed"})
	}
}

func validate(e Entry) error {
	if e.Category != "mood" && e.Category != "medical" && e.Category != "lifestyle" && e.Category != "personal" {
		return errors.New("invalid_category")
	}
	if strings.TrimSpace(e.Title) == "" || len([]rune(strings.TrimSpace(e.Title))) > 120 {
		return errors.New("invalid_title")
	}
	if len([]rune(e.Note)) > 2000 {
		return errors.New("note_too_long")
	}
	if e.MoodScore != nil && (*e.MoodScore < 1 || *e.MoodScore > 5) {
		return errors.New("invalid_mood_score")
	}
	if e.EnergyScore != nil && (*e.EnergyScore < 1 || *e.EnergyScore > 5) {
		return errors.New("invalid_energy_score")
	}
	if e.Category == "mood" && (e.MoodScore == nil || e.EnergyScore == nil) {
		return errors.New("mood_and_energy_required")
	}
	if e.Category != "mood" && (e.MoodScore != nil || e.EnergyScore != nil) {
		return errors.New("scores_only_for_mood_entries")
	}
	if !e.OccurredAt.IsZero() && (e.OccurredAt.After(time.Now().Add(5*time.Minute)) || e.OccurredAt.Before(time.Now().AddDate(-10, 0, 0))) {
		return errors.New("invalid_occurred_at")
	}
	return nil
}
func respond(w http.ResponseWriter, status int, v any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
