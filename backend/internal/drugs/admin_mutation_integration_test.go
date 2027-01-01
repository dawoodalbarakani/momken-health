package drugs

import (
	"context"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/database"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

func TestAdminUserStatusAndAuditAreAtomicPostgres(t *testing.T) {
	if os.Getenv("APP_ENV") != "development" || os.Getenv("DATABASE_URL") == "" {
		t.Skip("requires the Momken Health development PostgreSQL database")
	}
	ctx := context.Background()
	db, err := database.Open(ctx, os.Getenv("DATABASE_URL"))
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	if err := database.ApplyMigrations(ctx, db); err != nil {
		t.Fatal(err)
	}

	stamp := time.Now().UnixNano()
	actorPhone := fmt.Sprintf("+997%012d", stamp%1_000_000_000_000)
	targetPhone := fmt.Sprintf("+996%012d", stamp%1_000_000_000_000)
	var actorID, targetID string
	if err := db.QueryRowContext(ctx, `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, actorPhone).Scan(&actorID); err != nil {
		t.Fatal(err)
	}
	if err := db.QueryRowContext(ctx, `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, targetPhone).Scan(&targetID); err != nil {
		t.Fatal(err)
	}
	defer func() {
		_, _ = db.ExecContext(ctx, `DELETE FROM momken.audit_events WHERE actor_id=$1::uuid`, actorID)
		_, _ = db.ExecContext(ctx, `DELETE FROM momken.users WHERE id IN ($1::uuid,$2::uuid)`, actorID, targetID)
	}()

	handler := AdminHandler{DB: db}
	call := func(status string) *httptest.ResponseRecorder {
		body := `{"status":"` + status + `"}`
		req := httptest.NewRequest(http.MethodPatch, "/v1/admin/users/"+targetID+"/status", strings.NewReader(body))
		req = req.WithContext(identity.WithAuthenticatedUser(req.Context(), identity.AuthenticatedUser{ID: actorID, Roles: []string{"platform_admin"}}))
		w := httptest.NewRecorder()
		handler.ServeHTTP(w, req)
		return w
	}

	if w := call("suspended"); w.Code != http.StatusOK {
		t.Fatalf("suspend user: status=%d body=%s", w.Code, w.Body.String())
	}
	var status string
	if err := db.QueryRowContext(ctx, `SELECT status FROM momken.users WHERE id=$1::uuid`, targetID).Scan(&status); err != nil {
		t.Fatal(err)
	}
	if status != "suspended" {
		t.Fatalf("status=%q, want suspended", status)
	}
	var auditCount int
	if err := db.QueryRowContext(ctx, `SELECT count(*) FROM momken.audit_events WHERE actor_id=$1::uuid AND action='user_status_suspended' AND resource_id=$2`, actorID, targetID).Scan(&auditCount); err != nil {
		t.Fatal(err)
	}
	if auditCount != 1 {
		t.Fatalf("audit count=%d, want 1", auditCount)
	}

	if _, err = db.ExecContext(ctx, `DROP TRIGGER IF EXISTS test_fail_admin_status_audit ON momken.audit_events`); err != nil {
		t.Fatal(err)
	}
	if _, err = db.ExecContext(ctx, `
		CREATE OR REPLACE FUNCTION momken.test_fail_admin_status_audit() RETURNS trigger AS $func$
		BEGIN
			IF NEW.action LIKE 'user_status_%' THEN
				RAISE EXCEPTION 'forced audit failure';
			END IF;
			RETURN NEW;
		END;
		$func$ LANGUAGE plpgsql
	`); err != nil {
		t.Fatal(err)
	}
	if _, err = db.ExecContext(ctx, `
		CREATE TRIGGER test_fail_admin_status_audit BEFORE INSERT ON momken.audit_events
		FOR EACH ROW EXECUTE FUNCTION momken.test_fail_admin_status_audit()
	`); err != nil {
		t.Fatal(err)
	}
	defer func() {
		_, _ = db.ExecContext(ctx, `DROP TRIGGER IF EXISTS test_fail_admin_status_audit ON momken.audit_events`)
		_, _ = db.ExecContext(ctx, `DROP FUNCTION IF EXISTS momken.test_fail_admin_status_audit()`)
	}()

	if w := call("active"); w.Code != http.StatusInternalServerError {
		t.Fatalf("expected audit failure to fail the request, status=%d body=%s", w.Code, w.Body.String())
	}
	if err := db.QueryRowContext(ctx, `SELECT status FROM momken.users WHERE id=$1::uuid`, targetID).Scan(&status); err != nil {
		t.Fatal(err)
	}
	if status != "suspended" {
		t.Fatalf("status=%q after audit failure, want rollback to suspended", status)
	}
	if err := db.QueryRowContext(ctx, `SELECT count(*) FROM momken.audit_events WHERE actor_id=$1::uuid AND action='user_status_active' AND resource_id=$2`, actorID, targetID).Scan(&auditCount); err != nil {
		t.Fatal(err)
	}
	if auditCount != 0 {
		t.Fatalf("active audit count=%d after forced failure, want 0", auditCount)
	}
}
