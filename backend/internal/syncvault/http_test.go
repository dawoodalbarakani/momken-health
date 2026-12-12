package syncvault

import (
	"context"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type fakeStore struct {
	gotUser, gotScope, purpose                     string
	gotPayload                                     []byte
	snapshot                                       Snapshot
	putErr, getErr, grantErr, revokeErr, deleteErr error
	puts, grants, revokes, deletes                 int
}

func (f *fakeStore) Get(_ context.Context, userID, scope string, _ int) (Snapshot, error) {
	f.gotUser, f.gotScope = userID, scope
	return f.snapshot, f.getErr
}
func (f *fakeStore) Put(_ context.Context, userID, scope, key string, expected int64, payload []byte, digest string, _ int) (Snapshot, error) {
	f.gotUser, f.gotScope, f.gotPayload = userID, scope, payload
	f.puts++
	if f.putErr != nil {
		return Snapshot{}, f.putErr
	}
	f.snapshot = Snapshot{Scope: scope, Revision: expected + 1, Payload: payload, SHA256: digest, Purpose: f.purpose}
	return f.snapshot, nil
}
func (f *fakeStore) GrantConsent(_ context.Context, userID, scope, purpose string, version int) (Consent, error) {
	f.gotUser, f.gotScope, f.purpose = userID, scope, purpose
	f.grants++
	if f.grantErr != nil {
		return Consent{}, f.grantErr
	}
	return Consent{Scope: scope, Purpose: purpose, PolicyVersion: version, GrantedAt: time.Date(2026, 12, 5, 10, 0, 0, 0, time.UTC)}, nil
}
func (f *fakeStore) RevokeConsent(_ context.Context, userID, scope string) error {
	f.gotUser, f.gotScope = userID, scope
	f.revokes++
	return f.revokeErr
}
func (f *fakeStore) Delete(_ context.Context, userID, scope string, revision int64) error {
	f.gotUser, f.gotScope = userID, scope
	f.deletes++
	return f.deleteErr
}
func withPatient(r *http.Request) *http.Request {
	return r.WithContext(identity.WithAuthenticatedUser(r.Context(), identity.AuthenticatedUser{ID: "patient-123", Roles: []string{"patient"}}))
}
func putBody() string {
	return "{\"idempotency_key\":\"123e4567-e89b-12d3-a456-426614174000\",\"expected_revision\":0,\"encrypted_payload\":\"ciphertext\",\"sha256\":\"" + digest([]byte("ciphertext")) + "\",\"policy_version\":3}"
}

func TestPutStoresEncryptedPayloadForAuthenticatedPatient(t *testing.T) {
	store := &fakeStore{purpose: "Personal backup"}
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/profile", strings.NewReader(putBody())))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusOK {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
	if store.gotUser != "patient-123" || store.gotScope != "profile" || string(store.gotPayload) != "ciphertext" {
		t.Fatalf("unexpected stored identity/scope/payload: %+v", store)
	}
}

func TestPutRejectsPayloadDigestMismatchWithoutStoreWrite(t *testing.T) {
	store := &fakeStore{}
	body := strings.Replace(putBody(), digest([]byte("ciphertext")), strings.Repeat("0", 64), 1)
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/profile", strings.NewReader(body)))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusBadRequest || store.puts != 0 {
		t.Fatalf("status=%d puts=%d body=%s", res.Code, store.puts, res.Body.String())
	}
}

func TestPutReturnsConflictWhenServerRevisionChanged(t *testing.T) {
	store := &fakeStore{putErr: ErrRevisionConflict{CurrentRevision: 7}}
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/profile", strings.NewReader(putBody())))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusConflict || !strings.Contains(res.Body.String(), "\"current_revision\":7") {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
}

func TestPutRequiresActiveServerConsent(t *testing.T) {
	store := &fakeStore{putErr: ErrConsentRequired}
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/profile", strings.NewReader(putBody())))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusForbidden || !strings.Contains(res.Body.String(), "sync_consent_required") {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
}

func TestPutRejectsUnsupportedScopeAndUnauthenticatedRequests(t *testing.T) {
	store := &fakeStore{}
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/unknown", strings.NewReader("{}")))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusNotFound || store.puts != 0 {
		t.Fatalf("status=%d puts=%d", res.Code, store.puts)
	}
	res = httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, httptest.NewRequest(http.MethodGet, "/v1/patient/sync/profile", nil))
	if res.Code != http.StatusUnauthorized {
		t.Fatalf("unauthenticated status=%d", res.Code)
	}
}

func TestPutMapsIdempotencyKeyReuseWithDifferentPayloadToConflict(t *testing.T) {
	store := &fakeStore{putErr: ErrIdempotencyConflict}
	req := withPatient(httptest.NewRequest(http.MethodPut, "/v1/patient/sync/profile", strings.NewReader(putBody())))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusConflict || !strings.Contains(res.Body.String(), "idempotency_conflict") {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
}

func TestConsentGrantRequiresPurposeAndCurrentPolicy(t *testing.T) {
	store := &fakeStore{}
	body := "{\"purpose\":\"Personal encrypted backup\",\"policy_version\":3}"
	req := withPatient(httptest.NewRequest(http.MethodPost, "/v1/patient/sync/profile/consent", strings.NewReader(body)))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusOK || store.grants != 1 || store.gotUser != "patient-123" || store.purpose != "Personal encrypted backup" {
		t.Fatalf("status=%d store=%+v body=%s", res.Code, store, res.Body.String())
	}
}

func TestConsentGrantRejectsBlankPurpose(t *testing.T) {
	store := &fakeStore{}
	req := withPatient(httptest.NewRequest(http.MethodPost, "/v1/patient/sync/profile/consent", strings.NewReader("{\"purpose\":\"  \",\"policy_version\":3}")))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusBadRequest || store.grants != 0 {
		t.Fatalf("status=%d grants=%d", res.Code, store.grants)
	}
}

func TestConsentCanBeRevokedWithoutDeletingSnapshot(t *testing.T) {
	store := &fakeStore{}
	req := withPatient(httptest.NewRequest(http.MethodDelete, "/v1/patient/sync/profile/consent", nil))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusNoContent || store.revokes != 1 || store.deletes != 0 {
		t.Fatalf("status=%d revokes=%d deletes=%d", res.Code, store.revokes, store.deletes)
	}
}

func TestRemoteSnapshotDeletionRequiresExpectedRevision(t *testing.T) {
	store := &fakeStore{deleteErr: ErrRevisionConflict{CurrentRevision: 4}}
	req := withPatient(httptest.NewRequest(http.MethodDelete, "/v1/patient/sync/profile", strings.NewReader("{\"expected_revision\":2}")))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusConflict || store.deletes != 1 {
		t.Fatalf("status=%d deletes=%d body=%s", res.Code, store.deletes, res.Body.String())
	}
}

func TestGetRequiresActiveConsent(t *testing.T) {
	store := &fakeStore{getErr: ErrConsentRequired}
	req := withPatient(httptest.NewRequest(http.MethodGet, "/v1/patient/sync/profile", nil))
	res := httptest.NewRecorder()
	Handler{Store: store}.ServeHTTP(res, req)
	if res.Code != http.StatusForbidden {
		t.Fatalf("status=%d body=%s", res.Code, res.Body.String())
	}
}
