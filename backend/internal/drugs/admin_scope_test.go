package drugs

import (
	"context"
	"database/sql"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"testing"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
	_ "github.com/jackc/pgx/v5/stdlib"
)

func TestDemoAgentAdminReadsAreLimitedToSyntheticData(t *testing.T) {
	databaseURL := os.Getenv("DATABASE_URL")
	if databaseURL == "" {
		t.Skip("DATABASE_URL is not configured; integration test requires PostgreSQL")
	}
	db, err := sql.Open("pgx", databaseURL)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()

	var demoUserID string
	if err := db.QueryRowContext(context.Background(), `SELECT id::text FROM momken.users WHERE phone_e164='+967700000001'`).Scan(&demoUserID); err != nil {
		t.Fatal("development demo account is not seeded")
	}
	ctx := identity.WithAuthenticatedUser(context.Background(), identity.AuthenticatedUser{
		ID: demoUserID, Roles: []string{"demo_agent", "patient"},
	})
	handler := AdminHandler{DB: db}

	for _, path := range []string{"/v1/admin/users", "/v1/admin/patients"} {
		t.Run(path, func(t *testing.T) {
			req := httptest.NewRequest(http.MethodGet, path, nil).WithContext(ctx)
			w := httptest.NewRecorder()
			handler.ServeHTTP(w, req)
			if w.Code != http.StatusOK {
				t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
			}
			var response struct {
				Items []struct {
					Phone string `json:"phone"`
				} `json:"items"`
			}
			if err := json.Unmarshal(w.Body.Bytes(), &response); err != nil {
				t.Fatal(err)
			}
			for _, item := range response.Items {
				if item.Phone != "+967700000001" && item.Phone != "+967700009876" {
					t.Fatalf("demo response included a non-synthetic phone number")
				}
			}
		})
	}

	t.Run("audit events", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/v1/admin/audit", nil).WithContext(ctx)
		w := httptest.NewRecorder()
		handler.ServeHTTP(w, req)
		if w.Code != http.StatusOK {
			t.Fatalf("status=%d", w.Code)
		}
		var response struct {
			Items []struct {
				ActorID string `json:"actor_id"`
			} `json:"items"`
		}
		if err := json.Unmarshal(w.Body.Bytes(), &response); err != nil {
			t.Fatal(err)
		}
		for _, event := range response.Items {
			if event.ActorID != demoUserID {
				t.Fatal("demo agent received an audit event from another actor")
			}
		}
	})

	t.Run("overview activity", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/v1/admin/overview", nil).WithContext(ctx)
		w := httptest.NewRecorder()
		handler.ServeHTTP(w, req)
		if w.Code != http.StatusOK {
			t.Fatalf("status=%d", w.Code)
		}
		var response struct {
			Metrics struct {
				ActiveUsers     int64 `json:"active_users"`
				PatientProfiles int64 `json:"patient_profiles"`
				MedicalRecords  int64 `json:"medical_records"`
				AuditEvents24h  int64 `json:"audit_events_24h"`
			} `json:"metrics"`
			RecentActivity []struct {
				ID string `json:"id"`
			} `json:"recent_activity"`
		}
		if err := json.Unmarshal(w.Body.Bytes(), &response); err != nil {
			t.Fatal(err)
		}
		var expectedUsers, expectedPatients, expectedRecords, expectedAudit int64
		checks := []struct {
			query string
			dest  *int64
		}{
			{`SELECT count(*) FROM momken.users WHERE status='active' AND phone_e164 IN ` + demoSyntheticPhonesSQL, &expectedUsers},
			{`SELECT count(*) FROM momken.patient_profiles p JOIN momken.users u ON u.id=p.user_id WHERE u.phone_e164 IN ` + demoSyntheticPhonesSQL, &expectedPatients},
			{`SELECT count(*) FROM momken.medical_records mr JOIN momken.users u ON u.id=mr.patient_id WHERE u.phone_e164 IN ` + demoSyntheticPhonesSQL, &expectedRecords},
			{`SELECT count(*) FROM momken.audit_events WHERE actor_id=$1::uuid AND occurred_at >= now() - interval '24 hours'`, &expectedAudit},
		}
		for _, check := range checks {
			var err error
			if check.dest == &expectedAudit {
				err = db.QueryRowContext(context.Background(), check.query, demoUserID).Scan(check.dest)
			} else {
				err = db.QueryRowContext(context.Background(), check.query).Scan(check.dest)
			}
			if err != nil {
				t.Fatal(err)
			}
		}
		if response.Metrics.ActiveUsers != expectedUsers || response.Metrics.PatientProfiles != expectedPatients || response.Metrics.MedicalRecords != expectedRecords || response.Metrics.AuditEvents24h != expectedAudit {
			t.Fatalf("demo overview metrics were not scoped: got users=%d patients=%d records=%d audit=%d; want users=%d patients=%d records=%d audit=%d", response.Metrics.ActiveUsers, response.Metrics.PatientProfiles, response.Metrics.MedicalRecords, response.Metrics.AuditEvents24h, expectedUsers, expectedPatients, expectedRecords, expectedAudit)
		}
		var otherActorEvents int
		for _, event := range response.RecentActivity {
			var actor string
			if err := db.QueryRowContext(context.Background(), `SELECT actor_id::text FROM momken.audit_events WHERE event_id=$1::uuid`, event.ID).Scan(&actor); err != nil {
				t.Fatal(err)
			}
			if actor != demoUserID {
				otherActorEvents++
			}
		}
		if otherActorEvents != 0 {
			t.Fatalf("demo overview exposed %d events from other actors", otherActorEvents)
		}
	})
}
