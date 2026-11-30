package patient

import (
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

func WithUserID(ctx context.Context, id string) context.Context {
	return identity.WithAuthenticatedUser(ctx, identity.AuthenticatedUser{ID: id, Roles: []string{"patient"}})
}

type fakeStore struct {
	profile Profile
	saved   Profile
	err     error
}

func (f *fakeStore) Get(_ context.Context, userID string) (Profile, error) {
	f.profile.UserID = userID
	return f.profile, f.err
}
func (f *fakeStore) Save(_ context.Context, p Profile) (Profile, error) { f.saved = p; return p, f.err }
func TestGetReturnsOnlyAuthenticatedPatientProfile(t *testing.T) {
	s := &fakeStore{profile: Profile{FullName: "Patient", Sex: "female"}}
	r := httptest.NewRequest(http.MethodGet, "/v1/patient/profile", nil).WithContext(WithUserID(context.Background(), "patient-123"))
	w := httptest.NewRecorder()
	Handler{Store: s}.ServeHTTP(w, r)
	if w.Code != http.StatusOK {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	var got Profile
	if err := json.Unmarshal(w.Body.Bytes(), &got); err != nil {
		t.Fatal(err)
	}
	if got.UserID != "patient-123" || got.FullName != "Patient" {
		t.Fatalf("profile=%+v", got)
	}
}
func TestPutRejectsUnknownFieldsAndDoesNotAcceptUserID(t *testing.T) {
	s := &fakeStore{}
	r := httptest.NewRequest(http.MethodPut, "/v1/patient/profile", strings.NewReader(`{"user_id":"other","full_name":"A"}`)).WithContext(WithUserID(context.Background(), "patient-123"))
	w := httptest.NewRecorder()
	Handler{Store: s}.ServeHTTP(w, r)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if s.saved.UserID != "" {
		t.Fatal("untrusted profile was saved")
	}
}
func TestPutBindsProfileToAuthenticatedUser(t *testing.T) {
	s := &fakeStore{}
	r := httptest.NewRequest(http.MethodPut, "/v1/patient/profile", strings.NewReader(`{"full_name":"A Patient","date_of_birth":"1990-04-12","sex":"female","blood_type":"O+","height_cm":170,"weight_kg":65,"emergency_contact_name":"Contact","emergency_contact_phone":"+967771234567","allergies":"Penicillin","conditions":"Asthma"}`)).WithContext(WithUserID(context.Background(), "patient-123"))
	w := httptest.NewRecorder()
	Handler{Store: s}.ServeHTTP(w, r)
	if w.Code != http.StatusOK {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if s.saved.UserID != "patient-123" || s.saved.FullName != "A Patient" {
		t.Fatalf("saved=%+v", s.saved)
	}
}
func TestHandlerRequiresAuthenticatedUser(t *testing.T) {
	w := httptest.NewRecorder()
	Handler{Store: &fakeStore{}}.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/v1/patient/profile", nil))
	if w.Code != http.StatusUnauthorized {
		t.Fatalf("status=%d", w.Code)
	}
}
