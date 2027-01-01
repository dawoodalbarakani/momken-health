package database

import (
	"context"
	"database/sql"
	"os"
	"strings"
	"testing"
)

func TestApplyMigrationsIsIdempotent(t *testing.T) {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		t.Skip("DATABASE_URL is required for PostgreSQL integration test")
	}
	db, err := sql.Open("pgx", url)
	if err != nil {
		t.Fatalf("open database: %v", err)
	}
	defer db.Close()
	ctx := context.Background()
	if err := ApplyMigrations(ctx, db); err != nil {
		t.Fatalf("first migration run: %v", err)
	}
	var countAfterFirstRun int
	if err := db.QueryRowContext(ctx, "SELECT count(*) FROM momken.schema_migrations").Scan(&countAfterFirstRun); err != nil {
		t.Fatalf("count migrations after first run: %v", err)
	}
	if err := ApplyMigrations(ctx, db); err != nil {
		t.Fatalf("second migration run: %v", err)
	}
	var countAfterSecondRun int
	if err := db.QueryRowContext(ctx, "SELECT count(*) FROM momken.schema_migrations").Scan(&countAfterSecondRun); err != nil {
		t.Fatalf("count migrations after second run: %v", err)
	}
	if countAfterSecondRun != countAfterFirstRun {
		t.Fatalf("migration count changed from %d to %d after a repeated run", countAfterFirstRun, countAfterSecondRun)
	}
	var exists bool
	if err := db.QueryRowContext(ctx, "SELECT to_regclass('momken.audit_events') IS NOT NULL").Scan(&exists); err != nil {
		t.Fatalf("check audit table: %v", err)
	}
	if !exists {
		t.Fatal("momken.audit_events table was not created")
	}

	var journalPrivateDefault string
	if err := db.QueryRowContext(ctx, """SELECT column_default FROM information_schema.columns WHERE table_schema = 'momken' AND table_name = 'patient_journal_entries' AND column_name = 'is_private'""").Scan(&journalPrivateDefault); err != nil {
		t.Fatalf("read journal privacy default: %v", err)
	}
	if !strings.Contains(strings.ToLower(journalPrivateDefault), "true") {
		t.Fatalf("journal is_private default must be true, got %q", journalPrivateDefault)
	}
	for _, table := range []string{"users", "otp_challenges", "sessions", "user_roles", "patient_sync_consents", "patient_encrypted_sync_snapshots", "patient_sync_idempotency"} {
		var present bool
		if err := db.QueryRowContext(ctx, "SELECT to_regclass($1) IS NOT NULL", "momken."+table).Scan(&present); err != nil {
			t.Fatalf("check %s: %v", table, err)
		}
		if !present {
			t.Fatalf("momken.%s table was not created", table)
		}
	}
}
