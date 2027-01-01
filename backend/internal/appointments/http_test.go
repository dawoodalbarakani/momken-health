package appointments

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type availabilityTestStore struct {
	Store
	userID   string
	slots    []Slot
	updated  bool
	blocked  bool
	blockErr error
}

func (s *availabilityTestStore) ListClinicianSlots(_ context.Context, userID string, _, _ time.Time) ([]Slot, error) {
	s.userID = userID
	return s.slots, nil
}
func (s *availabilityTestStore) UpdateSlot(_ context.Context, userID, _ string, in SlotInput) (Slot, error) {
	s.userID, s.updated = userID, true
	return Slot{ID: "slot-1", StartsAt: in.StartsAt, EndsAt: in.EndsAt, VisitModes: in.VisitModes, Status: "available"}, nil
}
func (s *availabilityTestStore) BlockSlot(_ context.Context, userID, _ string) (Slot, error) {
	s.userID, s.blocked = userID, true
	if s.blockErr != nil {
		return Slot{}, s.blockErr
	}
	return Slot{ID: "slot-1", Status: "blocked"}, nil
}

func clinicianRequest(method, path, body string) *http.Request {
	r := httptest.NewRequest(method, path, strings.NewReader(body))
	return r.WithContext(identity.WithAuthenticatedUser(r.Context(), identity.AuthenticatedUser{ID: "clinician-user"}))
}

func TestClinicianCanListOwnScheduleIncludingBlockedSlots(t *testing.T) {
	store := &availabilityTestStore{slots: []Slot{{ID: "slot-1", Status: "available"}, {ID: "slot-2", Status: "blocked"}}}
	r := clinicianRequest(http.MethodGet, "/v1/clinician/availability?from=2026-12-04T00:00:00Z&to=2027-01-04T00:00:00Z", "")
	w := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(w, r)
	if w.Code != http.StatusOK {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if store.userID != "clinician-user" {
		t.Fatalf("schedule lookup was not scoped to authenticated clinician: %q", store.userID)
	}
	if !strings.Contains(w.Body.String(), `"status":"blocked"`) {
		t.Fatalf("blocked slot status missing: %s", w.Body.String())
	}
}

func TestClinicianCanUpdateOwnAvailableSlot(t *testing.T) {
	store := &availabilityTestStore{}
	start := time.Now().UTC().Add(time.Hour).Truncate(time.Second)
	body := fmt.Sprintf(`{"starts_at":%q,"ends_at":%q,"visit_modes":"in-person"}`, start.Format(time.RFC3339), start.Add(30*time.Minute).Format(time.RFC3339))
	r := clinicianRequest(http.MethodPut, "/v1/clinician/availability/slot-1", body)
	w := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(w, r)
	if w.Code != http.StatusOK || !store.updated || store.userID != "clinician-user" {
		t.Fatalf("status=%d updated=%v user=%q body=%s", w.Code, store.updated, store.userID, w.Body.String())
	}
}

func TestClinicianCannotBlockBookedSlot(t *testing.T) {
	store := &availabilityTestStore{blockErr: ErrSlotUnavailable}
	r := clinicianRequest(http.MethodPost, "/v1/clinician/availability/slot-1/block", "")
	w := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(w, r)
	if w.Code != http.StatusConflict || !store.blocked {
		t.Fatalf("status=%d blocked=%v body=%s", w.Code, store.blocked, w.Body.String())
	}
	if !errors.Is(store.blockErr, ErrSlotUnavailable) {
		t.Fatal("test must model a booked or otherwise unavailable slot")
	}
}
