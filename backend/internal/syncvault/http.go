package syncvault

import (
	"context"
	"crypto/sha256"
	"database/sql"
	"encoding/hex"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"regexp"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

const (
	CurrentPolicyVersion = 3
	MaxPayloadBytes      = 32 * 1024 * 1024
	MaxRequestBytes      = 34 * 1024 * 1024
)

var (
	ErrNotFound            = errors.New("encrypted sync snapshot not found")
	ErrConsentRequired     = errors.New("active sync consent is required")
	ErrIdempotencyConflict = errors.New("idempotency key was already used with another payload")
)

type ErrRevisionConflict struct{ CurrentRevision int64 }

func (e ErrRevisionConflict) Error() string { return "encrypted sync revision conflict" }

type Snapshot struct {
	Scope     string
	Revision  int64
	Payload   []byte
	SHA256    string
	Purpose   string
	UpdatedAt time.Time
}

type Consent struct {
	Scope         string
	Purpose       string
	PolicyVersion int
	GrantedAt     time.Time
	RevokedAt     *time.Time
}

type Store interface {
	Get(context.Context, string, string, int) (Snapshot, error)
	Put(context.Context, string, string, string, int64, []byte, string, int) (Snapshot, error)
	GrantConsent(context.Context, string, string, string, int) (Consent, error)
	RevokeConsent(context.Context, string, string) error
	Delete(context.Context, string, string, int64) error
}

type SQLStore struct{ DB *sql.DB }

func lockSyncScope(ctx context.Context, tx *sql.Tx, userID, scope string) error {
	_, err := tx.ExecContext(ctx, `SELECT pg_advisory_xact_lock(hashtextextended($1,0))`, userID+":"+scope)
	return err
}

func (s SQLStore) Get(ctx context.Context, userID, scope string, policyVersion int) (Snapshot, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil { return Snapshot{}, err }
	defer tx.Rollback()
	if err := lockSyncScope(ctx, tx, userID, scope); err != nil { return Snapshot{}, err }
	var result Snapshot
	err = tx.QueryRowContext(ctx, `SELECT snapshot.scope,snapshot.revision,snapshot.payload,snapshot.payload_sha256,
		snapshot.purpose,snapshot.updated_at
		FROM momken.patient_encrypted_sync_snapshots snapshot
		JOIN momken.patient_sync_consents consent ON consent.user_id=snapshot.user_id AND consent.scope=snapshot.scope
		WHERE snapshot.user_id=$1 AND snapshot.scope=$2 AND consent.policy_version=$3 AND consent.revoked_at IS NULL`,
		userID, scope, policyVersion).
		Scan(&result.Scope, &result.Revision, &result.Payload, &result.SHA256, &result.Purpose, &result.UpdatedAt)
	if errors.Is(err, sql.ErrNoRows) {
		var active bool
		if checkErr := tx.QueryRowContext(ctx, `SELECT EXISTS(SELECT 1 FROM momken.patient_sync_consents
			WHERE user_id=$1 AND scope=$2 AND policy_version=$3 AND revoked_at IS NULL)`, userID, scope, policyVersion).Scan(&active); checkErr != nil {
			return Snapshot{}, checkErr
		}
		if !active { return Snapshot{}, ErrConsentRequired }
		return Snapshot{}, ErrNotFound
	}
	if err != nil { return Snapshot{}, err }
	if err := tx.Commit(); err != nil { return Snapshot{}, err }
	return result, nil
}

func (s SQLStore) GrantConsent(ctx context.Context, userID, scope, purpose string, policyVersion int) (Consent, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil { return Consent{}, err }
	defer tx.Rollback()
	if err := lockSyncScope(ctx, tx, userID, scope); err != nil { return Consent{}, err }
	var result Consent
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_sync_consents(user_id,scope,purpose,policy_version,granted_at,revoked_at)
		VALUES($1,$2,$3,$4,now(),NULL)
		ON CONFLICT(user_id,scope) DO UPDATE SET purpose=EXCLUDED.purpose,policy_version=EXCLUDED.policy_version,
		granted_at=now(),revoked_at=NULL
		RETURNING scope,purpose,policy_version,granted_at,revoked_at`, userID, scope, purpose, policyVersion).
		Scan(&result.Scope, &result.Purpose, &result.PolicyVersion, &result.GrantedAt, &result.RevokedAt)
	if err != nil { return Consent{}, err }
	if err := tx.Commit(); err != nil { return Consent{}, err }
	return result, nil
}

func (s SQLStore) RevokeConsent(ctx context.Context, userID, scope string) error {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil { return err }
	defer tx.Rollback()
	if err := lockSyncScope(ctx, tx, userID, scope); err != nil { return err }
	if _, err := tx.ExecContext(ctx, `UPDATE momken.patient_sync_consents SET revoked_at=COALESCE(revoked_at,now())
		WHERE user_id=$1 AND scope=$2`, userID, scope); err != nil { return err }
	return tx.Commit()
}

func (s SQLStore) Delete(ctx context.Context, userID, scope string, expectedRevision int64) error {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return err
	}
	defer tx.Rollback()
	if err := lockSyncScope(ctx, tx, userID, scope); err != nil { return err }
	var current int64
	err = tx.QueryRowContext(ctx, `SELECT revision FROM momken.patient_encrypted_sync_snapshots WHERE user_id=$1 AND scope=$2 FOR UPDATE`, userID, scope).Scan(&current)
	if errors.Is(err, sql.ErrNoRows) {
		return ErrNotFound
	}
	if err != nil {
		return err
	}
	if current != expectedRevision {
		return ErrRevisionConflict{CurrentRevision: current}
	}
	if _, err = tx.ExecContext(ctx, `DELETE FROM momken.patient_encrypted_sync_snapshots WHERE user_id=$1 AND scope=$2`, userID, scope); err != nil {
		return err
	}
	return tx.Commit()
}

func (s SQLStore) Put(ctx context.Context, userID, scope, idempotencyKey string, expectedRevision int64, payload []byte, digest string, policyVersion int) (Snapshot, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Snapshot{}, err
	}
	defer tx.Rollback()
	if err := lockSyncScope(ctx, tx, userID, scope); err != nil { return Snapshot{}, err }

	var purpose string
	err = tx.QueryRowContext(ctx, `SELECT purpose FROM momken.patient_sync_consents
		WHERE user_id=$1 AND scope=$2 AND policy_version=$3 AND revoked_at IS NULL FOR SHARE`,
		userID, scope, policyVersion).Scan(&purpose)
	if errors.Is(err, sql.ErrNoRows) {
		return Snapshot{}, ErrConsentRequired
	}
	if err != nil {
		return Snapshot{}, err
	}

	var priorHash, priorPurpose string
	var priorRevision int64
	var priorAt time.Time
	err = tx.QueryRowContext(ctx, `SELECT payload_sha256,purpose,revision,committed_at FROM momken.patient_sync_idempotency
		WHERE user_id=$1 AND scope=$2 AND idempotency_key=$3`, userID, scope, idempotencyKey).
		Scan(&priorHash, &priorPurpose, &priorRevision, &priorAt)
	if err == nil {
		if priorHash != digest || priorPurpose != purpose {
			return Snapshot{}, ErrIdempotencyConflict
		}
		return Snapshot{Scope: scope, Revision: priorRevision, SHA256: priorHash, Purpose: priorPurpose, UpdatedAt: priorAt}, nil
	}
	if !errors.Is(err, sql.ErrNoRows) {
		return Snapshot{}, err
	}

	var currentRevision int64
	err = tx.QueryRowContext(ctx, `SELECT revision FROM momken.patient_encrypted_sync_snapshots WHERE user_id=$1 AND scope=$2 FOR UPDATE`, userID, scope).Scan(&currentRevision)
	if errors.Is(err, sql.ErrNoRows) {
		currentRevision = 0
	} else if err != nil {
		return Snapshot{}, err
	}
	if currentRevision != expectedRevision {
		return Snapshot{}, ErrRevisionConflict{CurrentRevision: currentRevision}
	}

	nextRevision := currentRevision + 1
	var updatedAt time.Time
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_encrypted_sync_snapshots(user_id,scope,revision,payload,payload_sha256,purpose,updated_at)
		VALUES($1,$2,$3,$4,$5,$6,now())
		ON CONFLICT(user_id,scope) DO UPDATE SET revision=EXCLUDED.revision,payload=EXCLUDED.payload,
		payload_sha256=EXCLUDED.payload_sha256,purpose=EXCLUDED.purpose,updated_at=now()
		RETURNING updated_at`, userID, scope, nextRevision, payload, digest, purpose).Scan(&updatedAt)
	if err != nil {
		return Snapshot{}, err
	}
	_, err = tx.ExecContext(ctx, `INSERT INTO momken.patient_sync_idempotency(user_id,scope,idempotency_key,payload_sha256,purpose,revision,committed_at)
		VALUES($1,$2,$3,$4,$5,$6,$7)`, userID, scope, idempotencyKey, digest, purpose, nextRevision, updatedAt)
	if err != nil {
		return Snapshot{}, err
	}
	if err = tx.Commit(); err != nil {
		return Snapshot{}, err
	}
	return Snapshot{Scope: scope, Revision: nextRevision, Payload: payload, SHA256: digest, Purpose: purpose, UpdatedAt: updatedAt}, nil
}

type Handler struct{ Store Store }

type putRequest struct {
	IdempotencyKey   string `json:"idempotency_key"`
	ExpectedRevision int64  `json:"expected_revision"`
	EncryptedPayload string `json:"encrypted_payload"`
	SHA256           string `json:"sha256"`
	PolicyVersion    int    `json:"policy_version"`
}

type consentRequest struct {
	Purpose       string `json:"purpose"`
	PolicyVersion int    `json:"policy_version"`
}

type deleteRequest struct {
	ExpectedRevision int64 `json:"expected_revision"`
}

var (
	scopePattern  = regexp.MustCompile(`^(profile|medical_records|medications|appointments|measurements|reminders|care_plans|journal|activity)$`)
	uuidPattern   = regexp.MustCompile(`^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$`)
	digestPattern = regexp.MustCompile(`^[0-9a-f]{64}$`)
)

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	parts := strings.Split(strings.Trim(strings.TrimPrefix(r.URL.Path, "/v1/patient/sync/"), "/"), "/")
	if len(parts) < 1 || len(parts) > 2 || !scopePattern.MatchString(parts[0]) {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "not_found"})
		return
	}
	scope := parts[0]
	if len(parts) == 2 {
		if parts[1] != "consent" {
			writeJSON(w, http.StatusNotFound, map[string]string{"error": "not_found"})
			return
		}
		h.serveConsent(w, r, user.ID, scope)
		return
	}
	switch r.Method {
	case http.MethodGet:
		result, err := h.Store.Get(r.Context(), user.ID, scope, CurrentPolicyVersion)
		switch {
		case errors.Is(err, ErrConsentRequired):
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "sync_consent_required"})
		case errors.Is(err, ErrNotFound):
			writeJSON(w, http.StatusNotFound, map[string]string{"error": "sync_snapshot_not_found"})
		case err != nil:
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "sync_snapshot_load_failed"})
		default:
			writeJSON(w, http.StatusOK, map[string]any{"scope": result.Scope, "revision": result.Revision, "encrypted_payload": string(result.Payload), "sha256": result.SHA256, "purpose": result.Purpose, "updated_at": result.UpdatedAt})
		}
	case http.MethodPut:
		r.Body = http.MaxBytesReader(w, r.Body, MaxRequestBytes)
		defer r.Body.Close()
		var in putRequest
		if !decodeJSON(w, r, &in) {
			return
		}
		if !uuidPattern.MatchString(in.IdempotencyKey) || in.ExpectedRevision < 0 ||
			len(in.EncryptedPayload) == 0 || len(in.EncryptedPayload) > MaxPayloadBytes ||
			!digestPattern.MatchString(in.SHA256) || in.PolicyVersion != CurrentPolicyVersion {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid_sync_request"})
			return
		}
		payload := []byte(in.EncryptedPayload)
		if digest(payload) != in.SHA256 {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "payload_digest_mismatch"})
			return
		}
		result, err := h.Store.Put(r.Context(), user.ID, scope, in.IdempotencyKey, in.ExpectedRevision, payload, in.SHA256, in.PolicyVersion)
		var conflict ErrRevisionConflict
		switch {
		case errors.As(err, &conflict):
			writeJSON(w, http.StatusConflict, map[string]any{"error": "revision_conflict", "current_revision": conflict.CurrentRevision})
		case errors.Is(err, ErrConsentRequired):
			writeJSON(w, http.StatusForbidden, map[string]string{"error": "sync_consent_required"})
		case errors.Is(err, ErrIdempotencyConflict):
			writeJSON(w, http.StatusConflict, map[string]string{"error": "idempotency_conflict"})
		case err != nil:
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "sync_snapshot_save_failed"})
		default:
			writeJSON(w, http.StatusOK, map[string]any{"scope": result.Scope, "revision": result.Revision, "sha256": result.SHA256, "purpose": result.Purpose, "updated_at": result.UpdatedAt})
		}
	case http.MethodDelete:
		r.Body = http.MaxBytesReader(w, r.Body, 8*1024)
		defer r.Body.Close()
		var in deleteRequest
		if !decodeJSON(w, r, &in) {
			return
		}
		if in.ExpectedRevision < 1 {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid_sync_delete"})
			return
		}
		err := h.Store.Delete(r.Context(), user.ID, scope, in.ExpectedRevision)
		var conflict ErrRevisionConflict
		switch {
		case errors.As(err, &conflict):
			writeJSON(w, http.StatusConflict, map[string]any{"error": "revision_conflict", "current_revision": conflict.CurrentRevision})
		case errors.Is(err, ErrNotFound):
			writeJSON(w, http.StatusNotFound, map[string]string{"error": "sync_snapshot_not_found"})
		case err != nil:
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "sync_snapshot_delete_failed"})
		default:
			w.WriteHeader(http.StatusNoContent)
		}
	default:
		w.Header().Set("Allow", "GET, PUT, DELETE")
		writeJSON(w, http.StatusMethodNotAllowed, map[string]string{"error": "method_not_allowed"})
	}
}

func (h Handler) serveConsent(w http.ResponseWriter, r *http.Request, userID, scope string) {
	switch r.Method {
	case http.MethodPost:
		r.Body = http.MaxBytesReader(w, r.Body, 8*1024)
		defer r.Body.Close()
		var in consentRequest
		if !decodeJSON(w, r, &in) {
			return
		}
		purpose := strings.TrimSpace(in.Purpose)
		if in.PolicyVersion != CurrentPolicyVersion || len([]rune(purpose)) == 0 || len([]rune(purpose)) > 200 {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid_sync_consent"})
			return
		}
		consent, err := h.Store.GrantConsent(r.Context(), userID, scope, purpose, in.PolicyVersion)
		if err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "sync_consent_save_failed"})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"scope": consent.Scope, "purpose": consent.Purpose, "policy_version": consent.PolicyVersion, "granted_at": consent.GrantedAt})
	case http.MethodDelete:
		if err := h.Store.RevokeConsent(r.Context(), userID, scope); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "sync_consent_revoke_failed"})
			return
		}
		w.WriteHeader(http.StatusNoContent)
	default:
		w.Header().Set("Allow", "POST, DELETE")
		writeJSON(w, http.StatusMethodNotAllowed, map[string]string{"error": "method_not_allowed"})
	}
}

func decodeJSON(w http.ResponseWriter, r *http.Request, target any) bool {
	decoder := json.NewDecoder(r.Body)
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(target); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid_request"})
		return false
	}
	if err := decoder.Decode(&struct{}{}); err != io.EOF {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid_request"})
		return false
	}
	return true
}

func digest(payload []byte) string {
	sum := sha256.Sum256(payload)
	return hex.EncodeToString(sum[:])
}

func writeJSON(w http.ResponseWriter, status int, value any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(value)
}
