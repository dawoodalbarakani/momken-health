package healthconnect

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"io"
	"math"
	"net/http"
	"regexp"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

var ErrConsentRequired = errors.New("health_connect_consent_required")
var packagePattern = regexp.MustCompile(`^[A-Za-z0-9_][A-Za-z0-9_.]{0,254}$`)

type Record struct {
	RecordID      string    `json:"record_id"`
	Metric        string    `json:"metric"`
	Value         float64   `json:"value"`
	Unit          string    `json:"unit"`
	RecordedAt    time.Time `json:"recorded_at"`
	SourcePackage string    `json:"source_package"`
}
type Status struct {
	Enabled      bool       `json:"enabled"`
	RecordCount  int        `json:"record_count"`
	LastSyncedAt *time.Time `json:"last_synced_at,omitempty"`
}
type SyncResult struct {
	Inserted int `json:"inserted"`
	Updated  int `json:"updated"`
	Total    int `json:"total"`
}
type Store interface {
	Status(context.Context, string) (Status, error)
	Enable(context.Context, string) error
	Revoke(context.Context, string) error
	Sync(context.Context, string, []Record) (SyncResult, error)
	ListRecords(context.Context, string) ([]Record, error)
}
type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		writeJSON(w, 401, map[string]string{"error": "unauthorized"})
		return
	}
	path := strings.Trim(strings.TrimPrefix(r.URL.Path, "/v1/patient/health-connect"), "/")
	switch path {
	case "":
		if r.Method != http.MethodGet {
			w.Header().Set("Allow", "GET")
			writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
			return
		}
		status, err := h.Store.Status(r.Context(), user.ID)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "health_connect_status_failed"})
			return
		}
		writeJSON(w, 200, status)
	case "records":
		if r.Method != http.MethodGet {
			w.Header().Set("Allow", "GET")
			writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
			return
		}
		records, err := h.Store.ListRecords(r.Context(), user.ID)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "health_connect_records_load_failed"})
			return
		}
		writeJSON(w, 200, records)
	case "consent":
		switch r.Method {
		case http.MethodPost:
			var body struct {
				Enabled bool `json:"enabled"`
			}
			if !decodeJSON(w, r, &body) {
				return
			}
			if !body.Enabled {
				writeJSON(w, 400, map[string]string{"error": "consent_must_be_explicitly_enabled"})
				return
			}
			if err := h.Store.Enable(r.Context(), user.ID); err != nil {
				writeJSON(w, 500, map[string]string{"error": "health_connect_consent_failed"})
				return
			}
			status, err := h.Store.Status(r.Context(), user.ID)
			if err != nil {
				writeJSON(w, 500, map[string]string{"error": "health_connect_status_failed"})
				return
			}
			writeJSON(w, 200, status)
		case http.MethodDelete:
			if err := h.Store.Revoke(r.Context(), user.ID); err != nil {
				writeJSON(w, 500, map[string]string{"error": "health_connect_revoke_failed"})
				return
			}
			writeJSON(w, 200, map[string]any{"enabled": false, "deleted_records": true})
		default:
			w.Header().Set("Allow", "POST, DELETE")
			writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
		}
	case "sync":
		if r.Method != http.MethodPost {
			w.Header().Set("Allow", "POST")
			writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
			return
		}
		var body struct {
			Records []Record `json:"records"`
		}
		if !decodeJSON(w, r, &body) {
			return
		}
		if len(body.Records) < 1 || len(body.Records) > 100 {
			writeJSON(w, 400, map[string]string{"error": "invalid_record_count"})
			return
		}
		seen := make(map[string]struct{}, len(body.Records))
		for _, record := range body.Records {
			if err := validateRecord(record); err != nil {
				writeJSON(w, 400, map[string]string{"error": "invalid_health_connect_record"})
				return
			}
			if _, exists := seen[record.RecordID]; exists {
				writeJSON(w, 400, map[string]string{"error": "duplicate_record_id"})
				return
			}
			seen[record.RecordID] = struct{}{}
		}
		result, err := h.Store.Sync(r.Context(), user.ID, body.Records)
		if errors.Is(err, ErrConsentRequired) {
			writeJSON(w, 403, map[string]string{"error": "health_connect_consent_required"})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "health_connect_sync_failed"})
			return
		}
		writeJSON(w, 200, result)
	default:
		writeJSON(w, 404, map[string]string{"error": "not_found"})
	}
}

func validateRecord(v Record) error {
	if len(v.RecordID) < 1 || len(v.RecordID) > 255 || strings.TrimSpace(v.RecordID) != v.RecordID || strings.ContainsAny(v.RecordID, "\x00\r\n") {
		return errors.New("invalid_record_id")
	}
	if !packagePattern.MatchString(v.SourcePackage) {
		return errors.New("invalid_source_package")
	}
	if v.RecordedAt.IsZero() || v.RecordedAt.After(time.Now().Add(5*time.Minute)) {
		return errors.New("invalid_recorded_at")
	}
	if math.IsNaN(v.Value) || math.IsInf(v.Value, 0) {
		return errors.New("invalid_value")
	}
	switch v.Metric {
	case "steps":
		if v.Unit != "count" || v.Value < 0 || v.Value > 200000 || math.Trunc(v.Value) != v.Value {
			return errors.New("invalid_steps")
		}
	case "sleep_duration":
		if v.Unit != "minutes" || v.Value <= 0 || v.Value > 1440 {
			return errors.New("invalid_sleep_duration")
		}
	default:
		return errors.New("unsupported_metric")
	}
	return nil
}

func decodeJSON(w http.ResponseWriter, r *http.Request, dst any) bool {
	d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 64*1024))
	d.DisallowUnknownFields()
	if err := d.Decode(dst); err != nil {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return false
	}
	if err := d.Decode(&struct{}{}); err != io.EOF {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return false
	}
	return true
}

// SQLStore persists only the user's explicitly consented, minimal wellness summaries.
type SQLStore struct{ DB *sql.DB }

func (s SQLStore) Status(ctx context.Context, uid string) (Status, error) {
	var v Status
	err := s.DB.QueryRowContext(ctx, `SELECT (c.enabled_at IS NOT NULL AND c.revoked_at IS NULL),COALESCE((SELECT count(*) FROM momken.patient_health_connect_records r WHERE r.patient_id=$1),0),(SELECT max(r.synced_at) FROM momken.patient_health_connect_records r WHERE r.patient_id=$1) FROM momken.patient_health_connect_consents c WHERE c.patient_id=$1`, uid).Scan(&v.Enabled, &v.RecordCount, &v.LastSyncedAt)
	if errors.Is(err, sql.ErrNoRows) {
		return v, nil
	}
	return v, err
}
func (s SQLStore) Enable(ctx context.Context, uid string) error {
	_, err := s.DB.ExecContext(ctx, `INSERT INTO momken.patient_health_connect_consents(patient_id,enabled_at,revoked_at,updated_at) VALUES($1,now(),NULL,now()) ON CONFLICT(patient_id) DO UPDATE SET enabled_at=now(),revoked_at=NULL,updated_at=now()`, uid)
	return err
}
func (s SQLStore) Revoke(ctx context.Context, uid string) error {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return err
	}
	defer tx.Rollback()
	if _, err = tx.ExecContext(ctx, `INSERT INTO momken.patient_health_connect_consents(patient_id,enabled_at,revoked_at,updated_at) VALUES($1,NULL,now(),now()) ON CONFLICT(patient_id) DO UPDATE SET revoked_at=now(),updated_at=now()`, uid); err != nil {
		return err
	}
	if _, err = tx.ExecContext(ctx, `DELETE FROM momken.patient_health_connect_records WHERE patient_id=$1`, uid); err != nil {
		return err
	}
	return tx.Commit()
}
func (s SQLStore) Sync(ctx context.Context, uid string, records []Record) (SyncResult, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return SyncResult{}, err
	}
	defer tx.Rollback()
	var enabled bool
	if err = tx.QueryRowContext(ctx, `SELECT (enabled_at IS NOT NULL AND revoked_at IS NULL) FROM momken.patient_health_connect_consents WHERE patient_id=$1 FOR SHARE`, uid).Scan(&enabled); err != nil {
		if errors.Is(err, sql.ErrNoRows) {
			return SyncResult{}, ErrConsentRequired
		}
		return SyncResult{}, err
	}
	if !enabled {
		return SyncResult{}, ErrConsentRequired
	}
	result := SyncResult{}
	for _, record := range records {
		var inserted bool
		err = tx.QueryRowContext(ctx, `INSERT INTO momken.patient_health_connect_records(patient_id,record_id,metric,value,unit,recorded_at,source_package,synced_at) VALUES($1,$2,$3,$4,$5,$6,$7,now()) ON CONFLICT(patient_id,record_id) DO UPDATE SET metric=EXCLUDED.metric,value=EXCLUDED.value,unit=EXCLUDED.unit,recorded_at=EXCLUDED.recorded_at,source_package=EXCLUDED.source_package,synced_at=now() RETURNING (xmax=0)`, uid, record.RecordID, record.Metric, record.Value, record.Unit, record.RecordedAt, record.SourcePackage).Scan(&inserted)
		if err != nil {
			return SyncResult{}, err
		}
		if inserted {
			result.Inserted++
		} else {
			result.Updated++
		}
	}
	if err = tx.QueryRowContext(ctx, `SELECT count(*) FROM momken.patient_health_connect_records WHERE patient_id=$1`, uid).Scan(&result.Total); err != nil {
		return SyncResult{}, err
	}
	if err = tx.Commit(); err != nil {
		return SyncResult{}, err
	}
	return result, nil
}

func writeJSON(w http.ResponseWriter, status int, value any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(value)
}

func (s SQLStore) ListRecords(ctx context.Context, uid string) ([]Record, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT record_id,metric,value::float8,unit,recorded_at,source_package FROM momken.patient_health_connect_records WHERE patient_id=$1 ORDER BY recorded_at DESC LIMIT 500`, uid)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]Record, 0)
	for rows.Next() {
		var record Record
		if err := rows.Scan(&record.RecordID, &record.Metric, &record.Value, &record.Unit, &record.RecordedAt, &record.SourcePackage); err != nil {
			return nil, err
		}
		out = append(out, record)
	}
	return out, rows.Err()
}
