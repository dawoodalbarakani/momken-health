package activity

import (
	"context"
	"database/sql"
	"encoding/json"
	"net/http"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type Event struct {
	ID         string `json:"id"`
	EventType  string `json:"event_type"`
	EntityType string `json:"entity_type"`
	EntityID   string `json:"entity_id,omitempty"`
	SummaryEN  string `json:"summary_en"`
	SummaryAR  string `json:"summary_ar"`
	OccurredAt string `json:"occurred_at"`
}
type Store interface {
	List(context.Context, string, int) ([]Event, error)
}
type SQLStore struct{ DB *sql.DB }

func (s SQLStore) List(ctx context.Context, patientID string, limit int) ([]Event, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT id::text,event_type,entity_type,COALESCE(entity_id::text,''),summary_en,summary_ar,occurred_at::text FROM momken.patient_activity_events WHERE patient_id=$1 ORDER BY occurred_at DESC LIMIT $2`, patientID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	events := make([]Event, 0)
	for rows.Next() {
		var e Event
		if err := rows.Scan(&e.ID, &e.EventType, &e.EntityType, &e.EntityID, &e.SummaryEN, &e.SummaryAR, &e.OccurredAt); err != nil {
			return nil, err
		}
		events = append(events, e)
	}
	return events, rows.Err()
}

type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	if r.Method != http.MethodGet {
		w.Header().Set("Allow", "GET")
		http.Error(w, `{"error":"method_not_allowed"}`, http.StatusMethodNotAllowed)
		return
	}
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		http.Error(w, `{"error":"unauthorized"}`, http.StatusUnauthorized)
		return
	}
	events, err := h.Store.List(r.Context(), user.ID, 100)
	if err != nil {
		http.Error(w, `{"error":"activity_load_failed"}`, http.StatusInternalServerError)
		return
	}
	_ = json.NewEncoder(w).Encode(events)
}
