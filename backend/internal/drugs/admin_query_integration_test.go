package drugs

import (
	"context"
	"database/sql"
	"encoding/json"
	_ "github.com/jackc/pgx/v5/stdlib"
	"os"
	"testing"
	"time"
)

func TestAdminUsersQueryScansJSONRoles(t *testing.T) {
	databaseURL := os.Getenv("DATABASE_URL")
	if databaseURL == "" {
		t.Skip("DATABASE_URL is not configured; integration test requires PostgreSQL")
	}
	db, err := sql.Open("pgx", databaseURL)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	rows, err := db.QueryContext(context.Background(), `SELECT u.id::text,u.phone_e164,u.status,u.created_at,COALESCE(p.full_name,''),COALESCE(json_agg(ur.role) FILTER (WHERE ur.role IS NOT NULL),'[]'::json)::text FROM momken.users u LEFT JOIN momken.patient_profiles p ON p.user_id=u.id LEFT JOIN momken.user_roles ur ON ur.user_id=u.id GROUP BY u.id,p.full_name ORDER BY u.created_at DESC LIMIT 500`)
	if err != nil {
		t.Fatal(err)
	}
	defer rows.Close()
	for rows.Next() {
		var id, phone, status, name string
		var created time.Time
		var rolesJSON string
		if err := rows.Scan(&id, &phone, &status, &created, &name, &rolesJSON); err != nil {
			t.Fatalf("scan failed: %v", err)
		}
		var roles []string
		if err := json.Unmarshal([]byte(rolesJSON), &roles); err != nil {
			t.Fatal(err)
		}
		t.Logf("scanned roles count=%d", len(roles))
	}
	if err := rows.Err(); err != nil {
		t.Fatal(err)
	}
}
