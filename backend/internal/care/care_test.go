package care

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

type fakeStore struct {
	created Item
	listed  []Item
	updated Item
	deleted string
}

func (f *fakeStore) List(_ context.Context, uid, kind string) ([]Item, error) {
	if uid != "patient-123" {
		panic("scope")
	}
	return f.listed, nil
}
func (f *fakeStore) Update(_ context.Context, uid, kind, id string, v Item) (Item, error) {
	if uid != "patient-123" {
		panic("scope")
	}
	f.updated = v
	v.ID = id
	v.Kind = kind
	return v, nil
}
func (f *fakeStore) Delete(_ context.Context, uid, kind, id string) error {
	if uid != "patient-123" {
		panic("scope")
	}
	f.deleted = id
	return nil
}
func (f *fakeStore) Create(_ context.Context, uid, kind string, v Item) (Item, error) {
	if uid != "patient-123" {
		panic("scope")
	}
	f.created = v
	v.ID = "item-1"
	return v, nil
}
func withUser(r *http.Request) *http.Request {
	return r.WithContext(identity.WithAuthenticatedUser(r.Context(), identity.AuthenticatedUser{ID: "patient-123", Roles: []string{"patient"}}))
}
func TestListIsPatientScoped(t *testing.T) {
	f := &fakeStore{listed: []Item{{ID: "a", Title: "Visit"}}}
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, withUser(httptest.NewRequest("GET", "/v1/patient/appointments", nil)))
	var got []Item
	if w.Code != 200 || json.Unmarshal(w.Body.Bytes(), &got) != nil || len(got) != 1 {
		t.Fatalf("%d %s", w.Code, w.Body.String())
	}
}
func TestCreateAppointment(t *testing.T) {
	f := &fakeStore{}
	startsAt := time.Now().Add(24 * time.Hour).UTC().Format(time.RFC3339)
	r := withUser(httptest.NewRequest("POST", "/v1/patient/appointments", strings.NewReader(fmt.Sprintf(`{"title":"Visit","starts_at":%q,"visit_type":"consultation"}`, startsAt))))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != 201 || f.created.PatientID != "" || f.created.StartsAt == nil {
		t.Fatalf("%d %+v %s", w.Code, f.created, w.Body.String())
	}
}
func TestRejectInvalidMeasurement(t *testing.T) {
	f := &fakeStore{}
	r := withUser(httptest.NewRequest("POST", "/v1/patient/measurements", strings.NewReader(`{"metric":"blood_pressure_systolic","value":0,"unit":"mmHg"}`)))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != 400 {
		t.Fatalf("%d %s", w.Code, w.Body.String())
	}
}
func TestRequiresAuthentication(t *testing.T) {
	w := httptest.NewRecorder()
	(Handler{Store: &fakeStore{}}).ServeHTTP(w, httptest.NewRequest("GET", "/v1/patient/reminders", nil))
	if w.Code != 401 {
		t.Fatalf("%d", w.Code)
	}
}
func TestRejectPastAppointment(t *testing.T) {
	past := time.Now().Add(-time.Hour)
	if validate("appointments", Item{Title: "visit", StartsAt: &past, VisitType: "consultation"}) == nil {
		t.Fatal("past accepted")
	}
}

func TestRejectsClientSuppliedPatientID(t *testing.T) {
	f := &fakeStore{}
	r := withUser(httptest.NewRequest("POST", "/v1/patient/appointments", strings.NewReader(`{"title":"Visit","starts_at":"2026-12-02T09:00:00Z","visit_type":"consultation","patient_id":"attacker"}`)))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if f.created.Title != "" {
		t.Fatal("request with client-supplied patient_id reached store")
	}
}
func TestRejectsOutOfRangeOxygenMeasurement(t *testing.T) {
	if validate("measurements", Item{Title: "oxygen", Metric: "oxygen_saturation_pct", Value: 120, Unit: "%"}) == nil {
		t.Fatal("out-of-range oxygen value accepted")
	}
}

func TestUpdateCareItemIsPatientScoped(t *testing.T) {
	f := &fakeStore{}
	startsAt := time.Now().Add(24 * time.Hour).UTC().Format(time.RFC3339)
	body := fmt.Sprintf(`{"title":"Updated visit","starts_at":%q,"visit_type":"consultation"}`, startsAt)
	r := withUser(httptest.NewRequest("PUT", "/v1/patient/appointments/item-123", strings.NewReader(body)))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != 200 || f.updated.Title != "Updated visit" || f.updated.PatientID != "" {
		t.Fatalf("status=%d body=%s item=%+v", w.Code, w.Body.String(), f.updated)
	}
}
func TestDeleteCareItemIsPatientScoped(t *testing.T) {
	f := &fakeStore{}
	r := withUser(httptest.NewRequest("DELETE", "/v1/patient/medications/item-456", nil))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != 204 || f.deleted != "item-456" {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
}
func TestRejectsUnknownCareItemAction(t *testing.T) {
	f := &fakeStore{}
	r := withUser(httptest.NewRequest("PATCH", "/v1/patient/reminders/item-1", strings.NewReader(`{}`)))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != 405 {
		t.Fatalf("status=%d", w.Code)
	}
}

func TestCreateHealthGoal(t *testing.T) {
	f := &fakeStore{}
	body := `{"title":"Daily walking","goal_type":"activity","target_value":30,"current_value":10,"unit":"minutes","frequency":"daily","notes":"Personal target"}`
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, withUser(httptest.NewRequest(http.MethodPost, "/v1/patient/goals", strings.NewReader(body))))
	if w.Code != http.StatusCreated || f.created.Title != "Daily walking" || f.created.TargetValue != 30 || f.created.CurrentValue != 10 {
		t.Fatalf("status=%d item=%+v body=%s", w.Code, f.created, w.Body.String())
	}
}
func TestRejectInvalidHealthGoal(t *testing.T) {
	cases := []Item{
		{Title: "Goal", GoalType: "activity", TargetValue: 0, Unit: "minutes", Frequency: "daily"},
		{Title: "Goal", GoalType: "clinical", TargetValue: 10, Unit: "x", Frequency: "daily"},
		{Title: "Goal", GoalType: "sleep", TargetValue: 10, CurrentValue: 11, Unit: "hours", Frequency: "daily"},
		{Title: "Goal", GoalType: "hydration", TargetValue: 2, Unit: "litres", Frequency: "sometimes"},
	}
	for _, item := range cases {
		if validate("goals", item) == nil {
			t.Fatalf("invalid goal accepted: %+v", item)
		}
	}
}

type fakeProgressStore struct {
	fakeStore
	entries []ProgressEntry
	created ProgressEntry
	target  float64
}

func (f *fakeProgressStore) ListProgress(_ context.Context, uid, goalID string) ([]ProgressEntry, error) {
	if uid != "patient-123" || goalID != "goal-1" {
		panic("progress scope")
	}
	return f.entries, nil
}
func (f *fakeProgressStore) CreateProgress(_ context.Context, uid, goalID string, v ProgressEntry) (ProgressEntry, error) {
	if uid != "patient-123" || goalID != "goal-1" {
		panic("progress scope")
	}
	if v.Value > f.target {
		return ProgressEntry{}, errors.New("invalid_progress")
	}
	f.created = v
	v.ID = "entry-1"
	return v, nil
}
func TestCreateGoalProgressEntry(t *testing.T) {
	f := &fakeProgressStore{target: 30}
	body := `{"value":12,"unit":"minutes","source":"manual","note":"Evening walk"}`
	r := withUser(httptest.NewRequest(http.MethodPost, "/v1/patient/goals/goal-1/progress", strings.NewReader(body)))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	if w.Code != http.StatusCreated || f.created.Value != 12 || f.created.Source != "manual" {
		t.Fatalf("status=%d entry=%+v body=%s", w.Code, f.created, w.Body.String())
	}
}
func TestListGoalProgressEntries(t *testing.T) {
	f := &fakeProgressStore{entries: []ProgressEntry{{ID: "p1", Value: 8, Unit: "minutes", Source: "manual"}}}
	r := withUser(httptest.NewRequest(http.MethodGet, "/v1/patient/goals/goal-1/progress", nil))
	w := httptest.NewRecorder()
	(Handler{Store: f}).ServeHTTP(w, r)
	var got []ProgressEntry
	if w.Code != 200 || json.Unmarshal(w.Body.Bytes(), &got) != nil || len(got) != 1 || got[0].Value != 8 {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
}
func TestRejectFutureGoalProgressTimestamp(t *testing.T) {
	future := time.Now().Add(10 * time.Minute)
	if validateProgress(ProgressEntry{Value: 3, Unit: "minutes", Source: "manual", RecordedAt: future}, 30) == nil {
		t.Fatal("future progress timestamp accepted")
	}
}

func TestRejectInvalidProgressEntries(t *testing.T) {
	cases := []ProgressEntry{{Value: -1, Unit: "minutes", Source: "manual"}, {Value: 31, Unit: "minutes", Source: "manual"}, {Value: 3, Unit: "minutes", Source: "fake_device"}, {Value: 3, Unit: "", Source: "manual"}}
	for _, v := range cases {
		if validateProgress(v, 30) == nil {
			t.Fatalf("invalid progress accepted: %+v", v)
		}
	}
}

func TestRejectPatientSuppliedAppointmentConfirmationStatus(t *testing.T) {
    startsAt := time.Now().Add(24 * time.Hour)
    for _, status := range []string{"confirmed", "completed", "archived"} {
        if err := validate("appointments", Item{Title: "Visit", StartsAt: &startsAt, VisitType: "consultation", Status: status}); err == nil || err.Error() != "invalid_appointment_status" {
            t.Fatalf("status %q should be rejected, got %v", status, err)
        }
    }
}

func TestAppointmentCancellationStatusIsAllowed(t *testing.T) {
    startsAt := time.Now().Add(24 * time.Hour)
    if err := validate("appointments", Item{Title: "Visit", StartsAt: &startsAt, VisitType: "consultation", Status: "cancelled"}); err != nil {
        t.Fatalf("cancellation status should be allowed: %v", err)
    }
}

func TestCanCancelPastAppointment(t *testing.T) {
    startsAt := time.Now().Add(-24 * time.Hour)
    if err := validate("appointments", Item{Title: "Visit", StartsAt: &startsAt, VisitType: "consultation", Status: "cancelled"}); err != nil {
        t.Fatalf("cancelling a past appointment should be allowed: %v", err)
    }
}

func TestAppointmentProviderDetailsValidation(t *testing.T) {
    startsAt := time.Now().Add(24 * time.Hour)
    valid := Item{Title: "Visit", StartsAt: &startsAt, VisitType: "consultation", ProviderName: "Dr. Sarah", ProviderSpecialty: "Family medicine", FacilityName: "Demo Clinic", Location: "Sanaa", VisitMode: "in-person", Notes: "Follow-up"}
    if err := validate("appointments", valid); err != nil { t.Fatalf("valid appointment details rejected: %v", err) }
    invalidMode := valid; invalidMode.VisitMode = "teleport"
    if err := validate("appointments", invalidMode); err == nil { t.Fatal("unsupported visit mode accepted") }
    tooLong := valid; tooLong.ProviderName = strings.Repeat("x", 161)
    if err := validate("appointments", tooLong); err == nil { t.Fatal("oversized provider name accepted") }
}
