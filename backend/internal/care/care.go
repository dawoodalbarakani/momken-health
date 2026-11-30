package care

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

type Item struct {
	ID             string     `json:"id,omitempty"`
	CreatedAt      time.Time  `json:"created_at,omitempty"`
	PatientID      string     `json:"-"`
	Kind           string     `json:"kind,omitempty"`
	Title          string     `json:"title"`
	Status         string     `json:"status,omitempty"`
	StartsAt       *time.Time `json:"starts_at,omitempty"`
	DueAt          *time.Time `json:"due_at,omitempty"`
	VisitType      string     `json:"visit_type,omitempty"`
	MedicationName string     `json:"medication_name,omitempty"`
	Dose           string     `json:"dose,omitempty"`
	Frequency      string     `json:"frequency,omitempty"`
	Metric         string     `json:"metric,omitempty"`
	Value          float64    `json:"value,omitempty"`
	Unit           string     `json:"unit,omitempty"`
	Source         string     `json:"source,omitempty"`
	Notes          string     `json:"notes,omitempty"`
	Enabled        *bool      `json:"enabled,omitempty"`
}
type Store interface {
	List(context.Context, string, string) ([]Item, error)
	Create(context.Context, string, string, Item) (Item, error)
	Update(context.Context, string, string, string, Item) (Item, error)
	Delete(context.Context, string, string, string) error
}
type SQLStore struct{ DB *sql.DB }

func (s SQLStore) List(ctx context.Context, uid, kind string) ([]Item, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT id::text,title,status,starts_at,due_at,created_at,payload FROM momken.patient_care_items WHERE patient_id=$1 AND kind=$2 ORDER BY COALESCE(starts_at,due_at,created_at) DESC LIMIT 200`, uid, kind)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]Item, 0)
	for rows.Next() {
		var v Item
		var payload []byte
		if err := rows.Scan(&v.ID, &v.Title, &v.Status, &v.StartsAt, &v.DueAt, &v.CreatedAt, &payload); err != nil {
			return nil, err
		}
		v.Kind = kind
		var extra Item
		if err := json.Unmarshal(payload, &extra); err != nil {
			return nil, err
		}
		v.VisitType = extra.VisitType
		v.MedicationName = extra.MedicationName
		v.Dose = extra.Dose
		v.Frequency = extra.Frequency
		v.Metric = extra.Metric
		v.Value = extra.Value
		v.Unit = extra.Unit
		v.Source = extra.Source
		v.Notes = extra.Notes
		v.Enabled = extra.Enabled
		v.Kind = kind
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) Create(ctx context.Context, uid, kind string, v Item) (Item, error) {
	payload, err := json.Marshal(v)
	if err != nil {
		return v, err
	}
	err = s.DB.QueryRowContext(ctx, `INSERT INTO momken.patient_care_items(patient_id,kind,title,status,starts_at,due_at,payload) VALUES($1,$2,$3,COALESCE(NULLIF($4,''),'active'),$5,$6,$7) RETURNING id::text,status,created_at`, uid, kind, v.Title, v.Status, v.StartsAt, v.DueAt, payload).Scan(&v.ID, &v.Status, &v.CreatedAt)
	v.Kind = kind
	return v, err
}

func (s SQLStore) Update(ctx context.Context, uid, kind, id string, v Item) (Item, error) {
	payload, err := json.Marshal(v)
	if err != nil {
		return v, err
	}
	err = s.DB.QueryRowContext(ctx, `UPDATE momken.patient_care_items SET title=$4,status=COALESCE(NULLIF($5,''),status),starts_at=$6,due_at=$7,payload=$8,updated_at=now() WHERE patient_id=$1 AND kind=$2 AND id::text=$3 RETURNING id::text,status,created_at`, uid, kind, id, v.Title, v.Status, v.StartsAt, v.DueAt, payload).Scan(&v.ID, &v.Status, &v.CreatedAt)
	v.Kind = kind
	return v, err
}
func (s SQLStore) Delete(ctx context.Context, uid, kind, id string) error {
	result, err := s.DB.ExecContext(ctx, `DELETE FROM momken.patient_care_items WHERE patient_id=$1 AND kind=$2 AND id::text=$3`, uid, kind, id)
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
	parts := strings.Split(strings.Trim(strings.TrimPrefix(r.URL.Path, "/v1/patient/"), "/"), "/")
	kind := parts[0]
	if kind != "appointments" && kind != "medications" && kind != "measurements" && kind != "reminders" {
		respond(w, 404, map[string]string{"error": "not_found"})
		return
	}
	id := ""
	if len(parts) == 2 {
		id = parts[1]
	} else if len(parts) > 2 {
		respond(w, 404, map[string]string{"error": "not_found"})
		return
	}
	if id != "" && (len(id) > 64 || strings.ContainsAny(id, "/\\")) {
		respond(w, 404, map[string]string{"error": "not_found"})
		return
	}
	switch r.Method {
	case http.MethodGet:
		if id != "" {
			respond(w, 405, map[string]string{"error": "method_not_allowed"})
			return
		}
		items, err := h.Store.List(r.Context(), user.ID, kind)
		if err != nil {
			respond(w, 500, map[string]string{"error": "care_items_load_failed"})
			return
		}
		respond(w, 200, items)
	case http.MethodPost:
		if id != "" {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		item, ok := decodeItem(w, r)
		if !ok {
			return
		}
		if err := validate(kind, item); err != nil {
			respond(w, 400, map[string]string{"error": err.Error()})
			return
		}
		saved, err := h.Store.Create(r.Context(), user.ID, kind, item)
		if err != nil {
			respond(w, 500, map[string]string{"error": "care_item_create_failed"})
			return
		}
		respond(w, 201, saved)
	case http.MethodPut:
		if id == "" {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		item, ok := decodeItem(w, r)
		if !ok {
			return
		}
		if err := validate(kind, item); err != nil {
			respond(w, 400, map[string]string{"error": err.Error()})
			return
		}
		saved, err := h.Store.Update(r.Context(), user.ID, kind, id, item)
		if errors.Is(err, sql.ErrNoRows) {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		if err != nil {
			respond(w, 500, map[string]string{"error": "care_item_update_failed"})
			return
		}
		respond(w, 200, saved)
	case http.MethodDelete:
		if id == "" {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		err := h.Store.Delete(r.Context(), user.ID, kind, id)
		if errors.Is(err, sql.ErrNoRows) {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		if err != nil {
			respond(w, 500, map[string]string{"error": "care_item_delete_failed"})
			return
		}
		w.WriteHeader(http.StatusNoContent)
	default:
		w.Header().Set("Allow", "GET, POST, PUT, DELETE")
		respond(w, 405, map[string]string{"error": "method_not_allowed"})
	}
}
func decodeItem(w http.ResponseWriter, r *http.Request) (Item, bool) {
	var item Item
	d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024))
	d.DisallowUnknownFields()
	if err := d.Decode(&item); err != nil {
		respond(w, 400, map[string]string{"error": "invalid_request"})
		return item, false
	}
	if err := d.Decode(&struct{}{}); err != io.EOF {
		respond(w, 400, map[string]string{"error": "invalid_request"})
		return item, false
	}
	return item, true
}

func validate(kind string, v Item) error {
	if n := len(strings.TrimSpace(v.Title)); n < 1 || n > 200 {
		return errors.New("invalid_title")
	}
	switch kind {
	case "appointments":
		if v.StartsAt == nil || !v.StartsAt.After(time.Now().Add(-time.Minute)) {
			return errors.New("invalid_starts_at")
		}
		if v.VisitType != "consultation" && v.VisitType != "follow-up" && v.VisitType != "checkup" {
			return errors.New("invalid_visit_type")
		}
	case "medications":
		if strings.TrimSpace(v.MedicationName) == "" || len(v.MedicationName) > 160 || strings.TrimSpace(v.Dose) == "" || len(v.Dose) > 120 {
			return errors.New("invalid_medication")
		}
		if v.Frequency != "daily" && v.Frequency != "twice" && v.Frequency != "as-needed" {
			return errors.New("invalid_frequency")
		}
	case "measurements":
		if v.Metric != "weight_kg" && v.Metric != "height_cm" && v.Metric != "blood_pressure_systolic" && v.Metric != "blood_pressure_diastolic" && v.Metric != "heart_rate_bpm" && v.Metric != "temperature_c" && v.Metric != "oxygen_saturation_pct" && v.Metric != "blood_glucose_mmol" {
			return errors.New("invalid_metric")
		}
		max := map[string]float64{"weight_kg": 500, "height_cm": 260, "blood_pressure_systolic": 300, "blood_pressure_diastolic": 200, "heart_rate_bpm": 300, "temperature_c": 50, "oxygen_saturation_pct": 100, "blood_glucose_mmol": 100}[v.Metric]
		if v.Value <= 0 || v.Value > max || len(v.Unit) == 0 || len(v.Unit) > 24 {
			return errors.New("invalid_measurement")
		}
		if v.Source == "" {
			v.Source = "manual"
		}
	case "reminders":
		if v.DueAt == nil || !v.DueAt.After(time.Now()) || len(v.Notes) > 1000 {
			return errors.New("invalid_reminder")
		}
	}
	return nil
}
func respond(w http.ResponseWriter, status int, v any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
