package activity

import (
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type fakeStore struct {
	patient string
	events  []Event
	err     error
}

func (f *fakeStore) List(_ context.Context, patient string, limit int) ([]Event, error) {
	f.patient = patient
	if limit != 100 {
		return nil, errors.New("unexpected limit")
	}
	return f.events, f.err
}
func TestActivityRequiresAuthenticatedPatient(t *testing.T) {
	store := &fakeStore{}
	req := httptest.NewRequest(http.MethodGet, "/v1/patient/activity", nil)
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusUnauthorized {
		t.Fatalf("status=%d", res.Code)
	}
}
func TestActivityListsOnlyAuthenticatedPatient(t *testing.T) {
	store := &fakeStore{events: []Event{{ID: "e1", SummaryEN: "Updated profile"}}}
	req := httptest.NewRequest(http.MethodGet, "/v1/patient/activity", nil).WithContext(identity.WithAuthenticatedUser(context.Background(), identity.AuthenticatedUser{ID: "patient-42", Roles: []string{"patient"}}))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusOK {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
	if store.patient != "patient-42" {
		t.Fatalf("queried patient %q", store.patient)
	}
	if !contains(res.Body.String(), "Updated profile") {
		t.Fatalf("missing event: %s", res.Body.String())
	}
}
func contains(s, part string) bool {
	for i := 0; i+len(part) <= len(s); i++ {
		if s[i:i+len(part)] == part {
			return true
		}
	}
	return false
}
