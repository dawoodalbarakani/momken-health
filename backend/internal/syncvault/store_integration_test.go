package syncvault

import (
	"context"
	"database/sql"
	"errors"
	"fmt"
	"os"
	"testing"
	"time"

	_ "github.com/jackc/pgx/v5/stdlib"
)

func TestPostgresEncryptedSyncLifecycle(t *testing.T) {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		t.Skip("DATABASE_URL is required for PostgreSQL integration test")
	}
	ctx := context.Background()
	db, err := sql.Open("pgx", url)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	phone := fmt.Sprintf("+1555%07d", time.Now().UnixNano()%10000000)
	var userID string
	if err := db.QueryRowContext(ctx, "INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text", phone).Scan(&userID); err != nil {
		t.Fatal(err)
	}
	defer db.ExecContext(ctx, "DELETE FROM momken.users WHERE id=$1", userID)

	store := SQLStore{DB: db}
	consent, err := store.GrantConsent(ctx, userID, "profile", "Personal encrypted backup", CurrentPolicyVersion)
	if err != nil {
		t.Fatalf("grant consent: %v", err)
	}
	if consent.RevokedAt != nil || consent.Purpose != "Personal encrypted backup" {
		t.Fatalf("unexpected consent: %+v", consent)
	}

	payload := []byte("client-side encrypted envelope")
	hash := digest(payload)
	key := "123e4567-e89b-12d3-a456-426614174000"
	first, err := store.Put(ctx, userID, "profile", key, 0, payload, hash, CurrentPolicyVersion)
	if err != nil {
		t.Fatalf("first put: %v", err)
	}
	if first.Revision != 1 || string(first.Payload) != string(payload) {
		t.Fatalf("unexpected first snapshot: %+v", first)
	}

	retry, err := store.Put(ctx, userID, "profile", key, 0, payload, hash, CurrentPolicyVersion)
	if err != nil {
		t.Fatalf("idempotent retry: %v", err)
	}
	if retry.Revision != first.Revision {
		t.Fatalf("retry revision=%d, want %d", retry.Revision, first.Revision)
	}

	if _, err := store.Put(ctx, userID, "profile", key, 0, []byte("different"), digest([]byte("different")), CurrentPolicyVersion); !errors.Is(err, ErrIdempotencyConflict) {
		t.Fatalf("expected idempotency conflict, got %v", err)
	}
	if _, err := store.Put(ctx, userID, "profile", "223e4567-e89b-12d3-a456-426614174000", 0, payload, hash, CurrentPolicyVersion); err == nil {
		t.Fatal("stale revision unexpectedly accepted")
	} else {
		var conflict ErrRevisionConflict
		if !errors.As(err, &conflict) || conflict.CurrentRevision != 1 {
			t.Fatalf("unexpected revision conflict: %v", err)
		}
	}

	loaded, err := store.Get(ctx, userID, "profile", CurrentPolicyVersion)
	if err != nil || loaded.Revision != 1 || string(loaded.Payload) != string(payload) {
		t.Fatalf("get snapshot=%+v err=%v", loaded, err)
	}
	if err := store.RevokeConsent(ctx, userID, "profile"); err != nil {
		t.Fatalf("revoke consent: %v", err)
	}
	if _, err := store.Get(ctx, userID, "profile", CurrentPolicyVersion); !errors.Is(err, ErrConsentRequired) {
		t.Fatalf("expected revoked consent to block read, got %v", err)
	}
	if _, err := store.Put(ctx, userID, "profile", "323e4567-e89b-12d3-a456-426614174000", 1, payload, hash, CurrentPolicyVersion); !errors.Is(err, ErrConsentRequired) {
		t.Fatalf("expected revoked consent to block upload, got %v", err)
	}

	if err := store.Delete(ctx, userID, "profile", 1); err != nil {
		t.Fatalf("explicit remote delete: %v", err)
	}
	if err := store.Delete(ctx, userID, "profile", 1); !errors.Is(err, ErrNotFound) {
		t.Fatalf("expected missing snapshot after delete, got %v", err)
	}
}

func TestRevokeConsentSerializesWithSyncWrites(t *testing.T) {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		t.Skip("DATABASE_URL is required for PostgreSQL integration test")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	db, err := sql.Open("pgx", url)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	db.SetMaxOpenConns(4)

	phone := fmt.Sprintf("+1555%07d", time.Now().UnixNano()%10000000)
	var userID string
	if err := db.QueryRowContext(ctx, "INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text", phone).Scan(&userID); err != nil {
		t.Fatal(err)
	}
	defer db.ExecContext(context.Background(), "DELETE FROM momken.users WHERE id=$1", userID)

	store := SQLStore{DB: db}
	if _, err := store.GrantConsent(ctx, userID, "profile", "Personal encrypted backup", CurrentPolicyVersion); err != nil {
		t.Fatal(err)
	}

	lockConn, err := db.Conn(ctx)
	if err != nil {
		t.Fatal(err)
	}
	defer lockConn.Close()
	lockTx, err := lockConn.BeginTx(ctx, nil)
	if err != nil {
		t.Fatal(err)
	}
	defer lockTx.Rollback()
	if _, err := lockTx.ExecContext(ctx, "SELECT pg_advisory_xact_lock(hashtextextended($1,0))", userID+":profile"); err != nil {
		t.Fatal(err)
	}

	started := make(chan struct{})
	revoked := make(chan error, 1)
	go func() {
		close(started)
		revoked <- store.RevokeConsent(ctx, userID, "profile")
	}()
	<-started
	select {
	case err := <-revoked:
		t.Fatalf("revocation completed while the sync scope lock was held: %v", err)
	case <-time.After(200 * time.Millisecond):
	}

	if err := lockTx.Commit(); err != nil {
		t.Fatal(err)
	}
	select {
	case err := <-revoked:
		if err != nil {
			t.Fatalf("revoke after lock release: %v", err)
		}
	case <-ctx.Done():
		t.Fatal("revocation did not finish after the sync scope lock was released")
	}

	payload := []byte("ciphertext")
	_, err = store.Put(ctx, userID, "profile", "423e4567-e89b-12d3-a456-426614174000", 0, payload, digest(payload), CurrentPolicyVersion)
	if !errors.Is(err, ErrConsentRequired) {
		t.Fatalf("sync write after committed revocation must be rejected, got %v", err)
	}
}
