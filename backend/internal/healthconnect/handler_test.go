package healthconnect

import (
	"context"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

type fakeStore struct {
	enabled bool
	records map[string]Record
	revoked bool
}

func (f *fakeStore) Status(_ context.Context, uid string) (Status, error) {
	if uid != "patient-123" {
		panic("patient scope")
	}
	return Status{Enabled: f.enabled, RecordCount: len(f.records)}, nil
}
func (f *fakeStore) Enable(_ context.Context, uid string) error {
	if uid != "patient-123" {
		panic("patient scope")
	}
	f.enabled = true
	f.revoked = false
	return nil
}
func (f *fakeStore) Revoke(_ context.Context, uid string) error {
	if uid != "patient-123" {
		panic("patient scope")
	}
	f.enabled = false
	f.revoked = true
	f.records = map[string]Record{}
	return nil
}
func (f *fakeStore) ListRecords(_ context.Context, uid string) ([]Record, error) {
	if uid != "patient-123" {
		panic("patient scope")
	}
	out := make([]Record, 0, len(f.records))
	for _, record := range f.records {
		out = append(out, record)
	}
	return out, nil
}
func (f *fakeStore) Sync(_ context.Context, uid string, records []Record) (SyncResult, error) {
	if uid != "patient-123" {
		panic("patient scope")
	}
	if !f.enabled {
		return SyncResult{}, ErrConsentRequired
	}
	if f.records == nil {
		f.records = map[string]Record{}
	}
	result := SyncResult{}
	for _, record := range records {
		if _, ok := f.records[record.RecordID]; ok {
			result.Updated++
		} else {
			result.Inserted++
		}
		f.records[record.RecordID] = record
	}
	result.Total = len(f.records)
	return result, nil
}
func hcRequest(method, path, body string) *http.Request {
	r := httptest.NewRequest(method, path, strings.NewReader(body))
	return r.WithContext(identity.WithAuthenticatedUser(r.Context(), identity.AuthenticatedUser{ID: "patient-123", Roles: []string{"patient"}}))
}
func TestHealthConnectStatusRequiresPatientSession(t *testing.T) {
	w := httptest.NewRecorder()
	(Handler{Store: &fakeStore{}}).ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/v1/patient/health-connect", nil))
	if w.Code != http.StatusUnauthorized {
		t.Fatalf("status=%d", w.Code)
	}
}
func TestHealthConnectConsentAndSyncLifecycle(t *testing.T) {
	store := &fakeStore{}
	h := Handler{Store: store}
	w := httptest.NewRecorder()
	h.ServeHTTP(w, hcRequest(http.MethodPost, "/v1/patient/health-connect/consent", `{"enabled":true}`))
	if w.Code != http.StatusOK || !store.enabled {
		t.Fatalf("enable status=%d body=%s", w.Code, w.Body.String())
	}
	body := `{"records":[{"record_id":"steps:2026-12-01","metric":"steps","value":6500,"unit":"count","recorded_at":"2026-11-30T12:00:00Z","source_package":"health_connect_aggregate"},{"record_id":"sleep:abc-123","metric":"sleep_duration","value":420,"unit":"minutes","recorded_at":"2026-11-30T06:00:00Z","source_package":"com.example.tracker"}]}`
	w = httptest.NewRecorder()
	h.ServeHTTP(w, hcRequest(http.MethodPost, "/v1/patient/health-connect/sync", body))
	if w.Code != http.StatusOK || len(store.records) != 2 {
		t.Fatalf("sync status=%d body=%s records=%d", w.Code, w.Body.String(), len(store.records))
	}
	w = httptest.NewRecorder()
	h.ServeHTTP(w, hcRequest(http.MethodPost, "/v1/patient/health-connect/sync", body))
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"updated":2`) {
		t.Fatalf("idempotent sync status=%d body=%s", w.Code, w.Body.String())
	}
	w = httptest.NewRecorder()
	h.ServeHTTP(w, hcRequest(http.MethodDelete, "/v1/patient/health-connect/consent", ""))
	if w.Code != http.StatusOK || store.enabled || len(store.records) != 0 || !store.revoked {
		t.Fatalf("revoke status=%d records=%d", w.Code, len(store.records))
	}
}
func TestHealthConnectSyncRequiresConsent(t *testing.T) {
	store := &fakeStore{}
	w := httptest.NewRecorder()
	(Handler{Store: store}).ServeHTTP(w, hcRequest(http.MethodPost, "/v1/patient/health-connect/sync", `{"records":[{"record_id":"steps:2026-11-30","metric":"steps","value":6500,"unit":"count","recorded_at":"2026-11-30T12:00:00Z","source_package":"health_connect_aggregate"}]}`))
	if w.Code != http.StatusForbidden {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
}
func TestHealthConnectRejectsInvalidRecords(t *testing.T) {
	cases := []string{`{"records":[{"record_id":"x","metric":"weight_kg","value":65,"unit":"kg","recorded_at":"2026-11-30T12:00:00Z","source_package":"com.example.app"}]}`, `{"records":[{"record_id":"x","metric":"steps","value":-1,"unit":"count","recorded_at":"2026-11-30T12:00:00Z","source_package":"com.example.app"}]}`, `{"records":[{"record_id":"x","metric":"steps","value":12,"unit":"count","recorded_at":"2026-11-30T12:00:00Z","source_package":"bad package"}]}`, `{"records":[],"patient_id":"attacker"}`, `{"records":[]} {}`}
	for _, body := range cases {
		store := &fakeStore{enabled: true}
		w := httptest.NewRecorder()
		(Handler{Store: store}).ServeHTTP(w, hcRequest(http.MethodPost, "/v1/patient/health-connect/sync", body))
		if w.Code != http.StatusBadRequest {
			t.Errorf("body=%s status=%d response=%s", body, w.Code, w.Body.String())
		}
	}
}
func TestValidateHealthConnectRecordRejectsFutureAndUnsupportedValues(t *testing.T) {
	future := time.Now().Add(10 * time.Minute)
	cases := []Record{{RecordID: "a", Metric: "steps", Value: 10, Unit: "count", RecordedAt: future, SourcePackage: "com.example.app"}, {RecordID: "b", Metric: "sleep_duration", Value: 1500, Unit: "minutes", RecordedAt: time.Now(), SourcePackage: "com.example.app"}}
	for _, record := range cases {
		if err := validateRecord(record); err == nil {
			t.Errorf("accepted %+v", record)
		}
	}
}

func TestListSyncedRecordsIsPatientScoped(t *testing.T) {
	store := &fakeStore{enabled: true, records: map[string]Record{"steps:2026-11-30": {RecordID: "steps:2026-11-30", Metric: "steps", Value: 6500, Unit: "count", RecordedAt: time.Date(2026, 11, 30, 12, 0, 0, 0, time.UTC), SourcePackage: "health_connect_aggregate"}}}
	w := httptest.NewRecorder()
	(Handler{Store: store}).ServeHTTP(w, hcRequest(http.MethodGet, "/v1/patient/health-connect/records", ""))
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), "steps:2026-11-30") {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
}
