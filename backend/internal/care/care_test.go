package care

import (
	"context"
	"encoding/json"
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
	r := withUser(httptest.NewRequest("POST", "/v1/patient/appointments", strings.NewReader(`{"title":"Visit","starts_at":"2026-12-02T09:00:00Z","visit_type":"consultation"}`)))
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
	body := `{"title":"Updated visit","starts_at":"2026-12-02T09:00:00Z","visit_type":"consultation"}`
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
