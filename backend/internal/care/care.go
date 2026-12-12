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
	ProviderName  string     `json:"provider_name,omitempty"`
	ProviderSpecialty string `json:"provider_specialty,omitempty"`
	FacilityName  string     `json:"facility_name,omitempty"`
	Location      string     `json:"location,omitempty"`
	VisitMode     string     `json:"visit_mode,omitempty"`
	MedicationName string    `json:"medication_name,omitempty"`
	Dose           string     `json:"dose,omitempty"`
	Frequency      string     `json:"frequency,omitempty"`
	Metric         string     `json:"metric,omitempty"`
	Value          float64    `json:"value,omitempty"`
	Unit           string     `json:"unit,omitempty"`
	Source         string     `json:"source,omitempty"`
	Notes          string     `json:"notes,omitempty"`
	GoalType       string     `json:"goal_type,omitempty"`
	TargetValue    float64    `json:"target_value,omitempty"`
	CurrentValue   float64    `json:"current_value,omitempty"`
	Enabled        *bool      `json:"enabled,omitempty"`
}
type ProgressEntry struct {
	ID         string    `json:"id,omitempty"`
	GoalID     string    `json:"goal_id,omitempty"`
	Value      float64   `json:"value"`
	Unit       string    `json:"unit"`
	Source     string    `json:"source"`
	Note       string    `json:"note,omitempty"`
	RecordedAt time.Time `json:"recorded_at"`
}
type ProgressStore interface {
	ListProgress(context.Context, string, string) ([]ProgressEntry, error)
	CreateProgress(context.Context, string, string, ProgressEntry) (ProgressEntry, error)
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
		v.ProviderName = extra.ProviderName
		v.ProviderSpecialty = extra.ProviderSpecialty
		v.FacilityName = extra.FacilityName
		v.Location = extra.Location
		v.VisitMode = extra.VisitMode
		v.MedicationName = extra.MedicationName
		v.Dose = extra.Dose
		v.Frequency = extra.Frequency
		v.Metric = extra.Metric
		v.Value = extra.Value
		v.Unit = extra.Unit
		v.Source = extra.Source
		v.Notes = extra.Notes
		v.GoalType = extra.GoalType
		v.TargetValue = extra.TargetValue
		v.CurrentValue = extra.CurrentValue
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
	if kind == "goals" {
		tx, err := s.DB.BeginTx(ctx, nil)
		if err != nil {
			return v, err
		}
		defer tx.Rollback()
		err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_care_items(patient_id,kind,title,status,payload) VALUES($1,'goals',$2,COALESCE(NULLIF($3,''),'active'),$4) RETURNING id::text,status,created_at`, uid, v.Title, v.Status, payload).Scan(&v.ID, &v.Status, &v.CreatedAt)
		if err != nil {
			return v, err
		}
		if v.CurrentValue > 0 {
			_, err = tx.ExecContext(ctx, `INSERT INTO momken.patient_goal_progress(patient_id,goal_id,value,unit,source,note,recorded_at) VALUES($1,$2::uuid,$3,$4,'manual','',$5)`, uid, v.ID, v.CurrentValue, v.Unit, v.CreatedAt)
			if err != nil {
				return v, err
			}
		}
		if err = tx.Commit(); err != nil {
			return v, err
		}
		v.Kind = kind
		return v, nil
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

func (s SQLStore) ListProgress(ctx context.Context, uid, goalID string) ([]ProgressEntry, error) {
	var exists bool
	if err := s.DB.QueryRowContext(ctx, `SELECT EXISTS(SELECT 1 FROM momken.patient_care_items WHERE id::text=$1 AND patient_id=$2 AND kind='goals')`, goalID, uid).Scan(&exists); err != nil {
		return nil, err
	}
	if !exists {
		return nil, sql.ErrNoRows
	}
	rows, err := s.DB.QueryContext(ctx, `SELECT p.id::text,p.goal_id::text,p.value::float8,p.unit,p.source,p.note,p.recorded_at FROM momken.patient_goal_progress p WHERE p.patient_id=$1 AND p.goal_id::text=$2 ORDER BY p.recorded_at ASC,p.created_at ASC LIMIT 500`, uid, goalID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]ProgressEntry, 0)
	for rows.Next() {
		var v ProgressEntry
		if err := rows.Scan(&v.ID, &v.GoalID, &v.Value, &v.Unit, &v.Source, &v.Note, &v.RecordedAt); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) CreateProgress(ctx context.Context, uid, goalID string, v ProgressEntry) (ProgressEntry, error) {
	if v.Source == "" {
		v.Source = "manual"
	}
	if v.RecordedAt.IsZero() {
		v.RecordedAt = time.Now().UTC()
	}
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return v, err
	}
	defer tx.Rollback()
	var target float64
	var unit string
	err = tx.QueryRowContext(ctx, `SELECT (payload->>'target_value')::float8,payload->>'unit' FROM momken.patient_care_items WHERE id::text=$1 AND patient_id=$2 AND kind='goals' FOR UPDATE`, goalID, uid).Scan(&target, &unit)
	if err != nil {
		return v, err
	}
	if err := validateProgress(v, target); err != nil || v.Unit != unit {
		return v, errors.New("invalid_progress")
	}
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_goal_progress(patient_id,goal_id,value,unit,source,note,recorded_at) VALUES($1,$2::uuid,$3,$4,$5,$6,$7) RETURNING id::text,goal_id::text,recorded_at`, uid, goalID, v.Value, v.Unit, v.Source, v.Note, v.RecordedAt).Scan(&v.ID, &v.GoalID, &v.RecordedAt)
	if err != nil {
		return v, err
	}
	_, err = tx.ExecContext(ctx, `UPDATE momken.patient_care_items SET payload=jsonb_set(payload,'{current_value}',to_jsonb($3::numeric),true),updated_at=now() WHERE id::text=$1 AND patient_id=$2 AND kind='goals'`, goalID, uid, v.Value)
	if err != nil {
		return v, err
	}
	if err = tx.Commit(); err != nil {
		return v, err
	}
	return v, nil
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
	if kind == "goals" && len(parts) == 3 && parts[1] != "" && parts[2] == "progress" {
		if len(parts[1]) > 64 || strings.ContainsAny(parts[1], "/\\") {
			respond(w, 404, map[string]string{"error": "not_found"})
			return
		}
		ps, ok := h.Store.(ProgressStore)
		if !ok {
			respond(w, 501, map[string]string{"error": "progress_not_supported"})
			return
		}
		switch r.Method {
		case http.MethodGet:
			entries, err := ps.ListProgress(r.Context(), user.ID, parts[1])
			if errors.Is(err, sql.ErrNoRows) {
				respond(w, 404, map[string]string{"error": "not_found"})
				return
			}
			if err != nil {
				respond(w, 500, map[string]string{"error": "goal_progress_load_failed"})
				return
			}
			respond(w, 200, entries)
		case http.MethodPost:
			entry, ok := decodeProgress(w, r)
			if !ok {
				return
			}
			if entry.Source == "" {
				entry.Source = "manual"
			}
			if entry.RecordedAt.IsZero() {
				entry.RecordedAt = time.Now().UTC()
			}
			if err := validateProgress(entry, 1000000); err != nil {
				respond(w, 400, map[string]string{"error": err.Error()})
				return
			}
			saved, err := ps.CreateProgress(r.Context(), user.ID, parts[1], entry)
			if errors.Is(err, sql.ErrNoRows) {
				respond(w, 404, map[string]string{"error": "not_found"})
				return
			}
			if err != nil {
				if err.Error() == "invalid_progress" {
					respond(w, 400, map[string]string{"error": "invalid_progress"})
					return
				}
				respond(w, 500, map[string]string{"error": "goal_progress_create_failed"})
				return
			}
			respond(w, 201, saved)
		default:
			w.Header().Set("Allow", "GET, POST")
			respond(w, 405, map[string]string{"error": "method_not_allowed"})
		}
		return
	}
	if kind != "appointments" && kind != "medications" && kind != "measurements" && kind != "reminders" && kind != "goals" {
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

func decodeProgress(w http.ResponseWriter, r *http.Request) (ProgressEntry, bool) {
	var v ProgressEntry
	d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024))
	d.DisallowUnknownFields()
	if err := d.Decode(&v); err != nil {
		respond(w, 400, map[string]string{"error": "invalid_request"})
		return v, false
	}
	if err := d.Decode(&struct{}{}); err != io.EOF {
		respond(w, 400, map[string]string{"error": "invalid_request"})
		return v, false
	}
	return v, true
}
func validateProgress(v ProgressEntry, target float64) error {
	if v.Value < 0 || v.Value > target || target <= 0 || v.Unit == "" || len(v.Unit) > 32 || v.Source != "" && v.Source != "manual" || len(v.Note) > 500 {
		return errors.New("invalid_progress")
	}
	if v.RecordedAt.IsZero() {
		v.RecordedAt = time.Now().UTC()
	}
	if v.RecordedAt.After(time.Now().Add(5 * time.Minute)) {
		return errors.New("invalid_progress")
	}
	return nil
}
func validate(kind string, v Item) error {
	if n := len(strings.TrimSpace(v.Title)); n < 1 || n > 200 {
		return errors.New("invalid_title")
	}
	switch kind {
	case "appointments":
		if v.Status != "" && v.Status != "active" && v.Status != "cancelled" {
			return errors.New("invalid_appointment_status")
		}
		if v.StartsAt == nil || (v.Status != "cancelled" && !v.StartsAt.After(time.Now().Add(-time.Minute))) {
			return errors.New("invalid_starts_at")
		}
		if len(v.ProviderName) > 160 || len(v.ProviderSpecialty) > 120 || len(v.FacilityName) > 160 || len(v.Location) > 240 || len(v.Notes) > 1000 {
			return errors.New("invalid_appointment_details")
		}
		if v.VisitMode != "" && v.VisitMode != "in-person" && v.VisitMode != "video" && v.VisitMode != "phone" {
			return errors.New("invalid_visit_mode")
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
	case "goals":
		validType := v.GoalType == "activity" || v.GoalType == "hydration" || v.GoalType == "sleep" || v.GoalType == "nutrition" || v.GoalType == "mindfulness" || v.GoalType == "other"
		if !validType || v.TargetValue <= 0 || v.TargetValue > 1000000 || v.CurrentValue < 0 || v.CurrentValue > v.TargetValue || strings.TrimSpace(v.Unit) == "" || len(v.Unit) > 32 || (v.Frequency != "daily" && v.Frequency != "weekly" && v.Frequency != "monthly") || len(v.Notes) > 1000 {
			return errors.New("invalid_goal")
		}
	}
	return nil
}
func respond(w http.ResponseWriter, status int, v any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
