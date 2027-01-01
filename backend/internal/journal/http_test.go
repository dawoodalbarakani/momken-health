package journal

import (
	"context"
	"database/sql"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type fakeStore struct {
	patient string
	entries []Entry
	created Entry
	err     error
}

func (f *fakeStore) List(_ context.Context, patient string, limit int) ([]Entry, error) {
	f.patient = patient
	return f.entries, nil
}
func (f *fakeStore) Create(_ context.Context, patient string, e Entry) (Entry, error) {
	f.patient = patient
	f.created = e
	e.ID = "entry-1"
	e.CreatedAt = time.Date(2026, 12, 3, 0, 0, 0, 0, time.UTC)
	return e, f.err
}
func (f *fakeStore) Delete(_ context.Context, patient, id string) error {
	f.patient = patient
	if id != "entry-1" {
		return sql.ErrNoRows
	}
	return nil
}
func patientRequest(method, body string) *http.Request {
	r := httptest.NewRequest(method, "/v1/patient/journal", strings.NewReader(body))
	return r.WithContext(identity.WithAuthenticatedUser(context.Background(), identity.AuthenticatedUser{ID: "patient-42", Roles: []string{"patient"}}))
}
func TestJournalRequiresAuthenticatedPatient(t *testing.T) {
	rr := httptest.NewRecorder()
	Handler{Store: &fakeStore{}}.ServeHTTP(rr, httptest.NewRequest(http.MethodGet, "/v1/patient/journal", nil))
	if rr.Code != 401 {
		t.Fatalf("status=%d", rr.Code)
	}
}
func TestCreateMoodEntryPersistsPatientAndScores(t *testing.T) {
	store := &fakeStore{}
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, patientRequest(http.MethodPost, `{"category":"mood","title":"Daily check-in","note":"Feeling okay","mood_score":4,"energy_score":3,"is_private":true}`))
	if rr.Code != 201 {
		t.Fatalf("status=%d body=%s", rr.Code, rr.Body.String())
	}
	if store.patient != "patient-42" || store.created.MoodScore == nil || *store.created.MoodScore != 4 || store.created.EnergyScore == nil || *store.created.EnergyScore != 3 || !store.created.IsPrivate {
		t.Fatalf("unexpected stored entry: %+v patient=%s", store.created, store.patient)
	}
}
func TestCreateJournalRejectsOutOfRangeMoodScore(t *testing.T) {
	rr := httptest.NewRecorder()
	Handler{Store: &fakeStore{}}.ServeHTTP(rr, patientRequest(http.MethodPost, `{"category":"mood","title":"Daily check-in","mood_score":6}`))
	if rr.Code != 400 {
		t.Fatalf("status=%d body=%s", rr.Code, rr.Body.String())
	}
}
func TestCreateJournalRejectsUnknownCategory(t *testing.T) {
	rr := httptest.NewRecorder()
	Handler{Store: &fakeStore{}}.ServeHTTP(rr, patientRequest(http.MethodPost, `{"category":"diagnosis","title":"x"}`))
	if rr.Code != 400 {
		t.Fatalf("status=%d", rr.Code)
	}
}
func TestListJournalIsPatientScoped(t *testing.T) {
	score := 4
	store := &fakeStore{entries: []Entry{{ID: "entry-1", Category: "mood", Title: "Daily check-in", MoodScore: &score}}}
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, patientRequest(http.MethodGet, ""))
	if rr.Code != 200 || store.patient != "patient-42" || !strings.Contains(rr.Body.String(), "Daily check-in") {
		t.Fatalf("status=%d patient=%s body=%s", rr.Code, store.patient, rr.Body.String())
	}
}

func TestDeleteJournalEntryIsPatientScoped(t *testing.T) {
	store := &fakeStore{}
	req := patientRequest(http.MethodDelete, "")
	req.URL.Path = "/v1/patient/journal/entry-1"
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, req)
	if rr.Code != http.StatusOK || store.patient != "patient-42" {
		t.Fatalf("status=%d patient=%q body=%s", rr.Code, store.patient, rr.Body.String())
	}
}

func TestDeleteJournalDoesNotRevealAnotherPatientsEntry(t *testing.T) {
	store := &fakeStore{}
	req := patientRequest(http.MethodDelete, "")
	req.URL.Path = "/v1/patient/journal/not-owned"
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, req)
	if rr.Code != http.StatusNotFound || store.patient != "patient-42" {
		t.Fatalf("status=%d patient=%q body=%s", rr.Code, store.patient, rr.Body.String())
	}
}

func TestMoodEntryRequiresBothScores(t *testing.T) {
	if err := validate(Entry{Category: "mood", Title: "Check-in"}); err == nil || err.Error() != "mood_and_energy_required" {
		t.Fatalf("expected mood_and_energy_required, got %v", err)
	}
}

func TestJournalNoteLengthIsBounded(t *testing.T) {
	if err := validate(Entry{Category: "personal", Title: "Note", Note: strings.Repeat("x", 2001)}); err == nil || err.Error() != "note_too_long" {
		t.Fatalf("expected note_too_long, got %v", err)
	}
}

func TestCreateJournalDefaultsToPrivate(t *testing.T) {
	store := &fakeStore{}
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, patientRequest(http.MethodPost, "{\"category\":\"personal\",\"title\":\"Private by default\"}"))
	if rr.Code != http.StatusCreated {
		t.Fatalf("status=%d body=%s", rr.Code, rr.Body.String())
	}
	if !store.created.IsPrivate {
		t.Fatalf("omitted is_private must default to private: %+v", store.created)
	}
}

func TestCreateJournalCanBeExplicitlyShared(t *testing.T) {
	store := &fakeStore{}
	rr := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(rr, patientRequest(http.MethodPost, "{\"category\":\"personal\",\"title\":\"Shared by choice\",\"is_private\":false}"))
	if rr.Code != http.StatusCreated {
		t.Fatalf("status=%d body=%s", rr.Code, rr.Body.String())
	}
	if store.created.IsPrivate {
		t.Fatalf("explicit is_private=false must remain shareable: %+v", store.created)
	}
}
