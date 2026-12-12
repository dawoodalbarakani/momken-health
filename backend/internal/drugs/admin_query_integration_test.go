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

func TestAdminPatientsQueryScansNullableFieldsAndPagination(t *testing.T) {
	databaseURL := os.Getenv("DATABASE_URL")
	if databaseURL == "" {
		t.Skip("DATABASE_URL is not configured; integration test requires PostgreSQL")
	}
	db, err := sql.Open("pgx", databaseURL)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	rows, err := db.QueryContext(context.Background(), `SELECT u.id::text,COALESCE(p.full_name,''),u.phone_e164,p.date_of_birth,p.sex,p.blood_type,p.updated_at FROM momken.patient_profiles p JOIN momken.users u ON u.id=p.user_id WHERE u.status <> 'deleted' AND ($1='' OR p.full_name ILIKE $2 OR u.phone_e164 ILIKE $2) ORDER BY p.updated_at DESC,u.id DESC LIMIT $3 OFFSET $4`, "", "%%", 50, 0)
	if err != nil {
		t.Fatal(err)
	}
	defer rows.Close()
	for rows.Next() {
		var id, name, phone string
		var dob, sex, blood sql.NullString
		var updated time.Time
		if err := rows.Scan(&id, &name, &phone, &dob, &sex, &blood, &updated); err != nil {
			t.Fatalf("scan failed: %v", err)
		}
	}
	if err := rows.Err(); err != nil {
		t.Fatal(err)
	}
}
