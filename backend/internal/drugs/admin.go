package drugs

import (
	"crypto/sha256"
	"database/sql"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
	"io"
	"log"
	"net/http"
	"net/url"
	"strings"
	"time"
)

type AdminHandler struct{ DB *sql.DB }

// Demo users may inspect only explicitly seeded synthetic accounts in the DEV database.
const demoSyntheticPhonesSQL = "('+967700000001', '+967700009876')"

func isDemoAgentRequest(r *http.Request) bool {
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		return false
	}
	demo, admin := false, false
	for _, role := range user.Roles {
		if role == "demo_agent" {
			demo = true
		}
		if role == "platform_admin" {
			admin = true
		}
	}
	return demo && !admin
}

type sourceApproval struct {
	EvidenceURL string `json:"evidence_url"`
	Notes       string `json:"verification_notes"`
}

func parseSourceApproval(body []byte) (sourceApproval, error) {
	var in sourceApproval
	if err := strictAdminDecode(body, &in); err != nil {
		return in, errors.New("invalid source approval payload")
	}
	in.EvidenceURL = strings.TrimSpace(in.EvidenceURL)
	in.Notes = strings.TrimSpace(in.Notes)
	u, err := url.ParseRequestURI(in.EvidenceURL)
	if err != nil || u.Scheme != "https" || u.Host == "" {
		return in, errors.New("verification evidence must be an HTTPS URL")
	}
	if len(in.Notes) < 30 || len(in.Notes) > 2000 {
		return in, errors.New("verification notes must be between 30 and 2000 characters")
	}
	return in, nil
}

func parseImportBatchID(id string) (string, error) {
	if !isUUID(id) {
		return "", errors.New("invalid import batch ID")
	}
	return id, nil
}

type importSubmission struct {
	SourceID      string          `json:"source_id"`
	CountryCode   string          `json:"country_code"`
	SourceVersion string          `json:"source_version"`
	Payload       json.RawMessage `json:"payload"`
}

func parseImportSubmission(body []byte) (importSubmission, string, error) {
	var in importSubmission
	if err := strictAdminDecode(body, &in); err != nil {
		return in, "", errors.New("invalid JSON submission")
	}
	if len(in.SourceID) != 36 || !isUUID(in.SourceID) {
		return in, "", errors.New("source_id must be a UUID")
	}
	if len(in.CountryCode) != 2 || !isASCIIAlpha(in.CountryCode) {
		return in, "", errors.New("country_code must be a two-letter ISO code")
	}
	in.CountryCode = strings.ToUpper(in.CountryCode)
	in.SourceVersion = strings.TrimSpace(in.SourceVersion)
	if in.SourceVersion == "" || len(in.SourceVersion) > 100 {
		return in, "", errors.New("source_version is required and must be at most 100 characters")
	}
	if len(in.Payload) == 0 || !json.Valid(in.Payload) {
		return in, "", errors.New("payload must be valid JSON")
	}
	var payload ImportPayload
	dec := json.NewDecoder(strings.NewReader(string(in.Payload)))
	dec.DisallowUnknownFields()
	if err := dec.Decode(&payload); err != nil {
		return in, "", fmt.Errorf("invalid payload: %w", err)
	}
	if err := dec.Decode(&struct{}{}); err != io.EOF {
		return in, "", errors.New("payload must contain exactly one JSON value")
	}
	if err := ValidateImportPayload(payload); err != nil {
		return in, "", err
	}
	sum := sha256.Sum256(in.Payload)
	return in, hex.EncodeToString(sum[:]), nil
}

func isUUID(s string) bool {
	if len(s) != 36 {
		return false
	}
	for i, c := range s {
		if i == 8 || i == 13 || i == 18 || i == 23 {
			if c != '-' {
				return false
			}
			continue
		}
		if !((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')) {
			return false
		}
	}
	return true
}

func isASCIIAlpha(s string) bool {
	for _, c := range s {
		if !((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
			return false
		}
	}
	return true
}

func (h AdminHandler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	switch {
	case r.Method == http.MethodPost && r.URL.Path == "/v1/admin/users":
		h.createAdminUser(w, r)
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/patients/"):
		id := strings.TrimPrefix(r.URL.Path, "/v1/admin/patients/")
		h.updateAdminPatient(w, r, id)
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/users":
		page, pageSize, query, err := parseAdminListQuery(r.URL.Query())
		if err != nil {
			http.Error(w, `{"error":"invalid_users_query"}`, 400)
			return
		}
		pattern := "%" + query + "%"
		demoOnly := isDemoAgentRequest(r)
		var total int64
		usersCountSQL := `SELECT count(*) FROM momken.users u LEFT JOIN momken.patient_profiles p ON p.user_id=u.id WHERE u.status <> 'deleted' AND (NOT $3::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND ($1='' OR u.phone_e164 ILIKE $2 OR p.full_name ILIKE $2 OR EXISTS(SELECT 1 FROM momken.user_roles x WHERE x.user_id=u.id AND x.role ILIKE $2))`
		if err := h.DB.QueryRowContext(r.Context(), usersCountSQL, query, pattern, demoOnly).Scan(&total); err != nil {
			http.Error(w, `{"error":"admin_users_failed"}`, 500)
			return
		}
		usersListSQL := `SELECT u.id::text,u.phone_e164,u.status,u.created_at,COALESCE(p.full_name,''),COALESCE(json_agg(ur.role) FILTER (WHERE ur.role IS NOT NULL),'[]'::json)::text FROM momken.users u LEFT JOIN momken.patient_profiles p ON p.user_id=u.id LEFT JOIN momken.user_roles ur ON ur.user_id=u.id WHERE u.status <> 'deleted' AND (NOT $3::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND ($1='' OR u.phone_e164 ILIKE $2 OR p.full_name ILIKE $2 OR EXISTS(SELECT 1 FROM momken.user_roles x WHERE x.user_id=u.id AND x.role ILIKE $2)) GROUP BY u.id,p.full_name ORDER BY u.created_at DESC,u.id DESC LIMIT $4 OFFSET $5`
		rows, err := h.DB.QueryContext(r.Context(), usersListSQL, query, pattern, demoOnly, pageSize, (page-1)*pageSize)
		if err != nil {
			http.Error(w, `{"error":"admin_users_failed"}`, 500)
			return
		}
		defer rows.Close()
		out := []map[string]any{}
		for rows.Next() {
			var id, phone, status, name, rolesJSON string
			var created time.Time
			if err := rows.Scan(&id, &phone, &status, &created, &name, &rolesJSON); err != nil {
				http.Error(w, `{"error":"admin_users_failed"}`, 500)
				return
			}
			var roles []string
			if err := json.Unmarshal([]byte(rolesJSON), &roles); err != nil {
				http.Error(w, `{"error":"admin_users_failed"}`, 500)
				return
			}
			out = append(out, map[string]any{"id": id, "phone": phone, "status": status, "created_at": created, "full_name": name, "roles": roles})
		}
		if err := rows.Err(); err != nil {
			http.Error(w, `{"error":"admin_users_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]any{"items": out, "total": total, "page": page, "page_size": pageSize})
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/patients":
		page, pageSize, query, err := parseAdminListQuery(r.URL.Query())
		if err != nil {
			http.Error(w, `{"error":"invalid_patients_query"}`, 400)
			return
		}
		pattern := "%" + query + "%"
		demoOnly := isDemoAgentRequest(r)
		var total int64
		patientsCountSQL := `SELECT count(*) FROM momken.patient_profiles p JOIN momken.users u ON u.id=p.user_id WHERE u.status <> 'deleted' AND (NOT $3::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND ($1='' OR p.full_name ILIKE $2 OR u.phone_e164 ILIKE $2)`
		if err := h.DB.QueryRowContext(r.Context(), patientsCountSQL, query, pattern, demoOnly).Scan(&total); err != nil {
			http.Error(w, `{"error":"admin_patients_failed"}`, 500)
			return
		}
		patientsListSQL := `SELECT u.id::text,COALESCE(p.full_name,''),u.phone_e164,p.date_of_birth,p.sex,p.blood_type,p.updated_at FROM momken.patient_profiles p JOIN momken.users u ON u.id=p.user_id WHERE u.status <> 'deleted' AND (NOT $3::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND ($1='' OR p.full_name ILIKE $2 OR u.phone_e164 ILIKE $2) ORDER BY p.updated_at DESC,u.id DESC LIMIT $4 OFFSET $5`
		rows, err := h.DB.QueryContext(r.Context(), patientsListSQL, query, pattern, demoOnly, pageSize, (page-1)*pageSize)
		if err != nil {
			http.Error(w, `{"error":"admin_patients_failed"}`, 500)
			return
		}
		defer rows.Close()
		out := []map[string]any{}
		for rows.Next() {
			var id, name, phone string
			var dob, sex, blood sql.NullString
			var updated time.Time
			if err := rows.Scan(&id, &name, &phone, &dob, &sex, &blood, &updated); err != nil {
				http.Error(w, `{"error":"admin_patients_failed"}`, 500)
				return
			}
			out = append(out, map[string]any{"id": id, "full_name": name, "phone": phone, "date_of_birth": dob, "sex": sex, "blood_type": blood, "updated_at": updated})
		}
		if err := rows.Err(); err != nil {
			http.Error(w, `{"error":"admin_patients_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]any{"items": out, "total": total, "page": page, "page_size": pageSize})
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/audit":
		page, pageSize, query, err := parseAuditQuery(r.URL.Query())
		if err != nil {
			http.Error(w, `{"error":"invalid_audit_query"}`, http.StatusBadRequest)
			return
		}
		pattern := "%" + query + "%"
		demoOnly := isDemoAgentRequest(r)
		user, _ := identity.UserFromContext(r.Context())
		var total int64
		auditCountSQL := `SELECT count(*) FROM momken.audit_events WHERE (NOT $3::boolean OR actor_id=$4::uuid) AND ($1 = '' OR action ILIKE $2 OR resource_type ILIKE $2 OR COALESCE(resource_id,'') ILIKE $2 OR COALESCE(actor_id::text,'') ILIKE $2)`
		if err := h.DB.QueryRowContext(r.Context(), auditCountSQL, query, pattern, demoOnly, user.ID).Scan(&total); err != nil {
			http.Error(w, `{"error":"admin_audit_failed"}`, http.StatusInternalServerError)
			return
		}
		auditListSQL := `SELECT event_id::text,action,resource_type,COALESCE(resource_id,''),COALESCE(actor_id::text,''),occurred_at FROM momken.audit_events WHERE (NOT $3::boolean OR actor_id=$4::uuid) AND ($1 = '' OR action ILIKE $2 OR resource_type ILIKE $2 OR COALESCE(resource_id,'') ILIKE $2 OR COALESCE(actor_id::text,'') ILIKE $2) ORDER BY occurred_at DESC,event_id DESC LIMIT $5 OFFSET $6`
		rows, err := h.DB.QueryContext(r.Context(), auditListSQL, query, pattern, demoOnly, user.ID, pageSize, (page-1)*pageSize)
		if err != nil {
			http.Error(w, `{"error":"admin_audit_failed"}`, http.StatusInternalServerError)
			return
		}
		defer rows.Close()
		out := []map[string]any{}
		for rows.Next() {
			var id, action, kind, resource, actor string
			var at time.Time
			if err := rows.Scan(&id, &action, &kind, &resource, &actor, &at); err != nil {
				http.Error(w, `{"error":"admin_audit_failed"}`, http.StatusInternalServerError)
				return
			}
			out = append(out, map[string]any{"id": id, "action": action, "resource_type": kind, "resource_id": resource, "actor_id": actor, "occurred_at": at})
		}
		if err := rows.Err(); err != nil {
			http.Error(w, `{"error":"admin_audit_failed"}`, http.StatusInternalServerError)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]any{"items": out, "total": total, "page": page, "page_size": pageSize})
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/users/") && strings.HasSuffix(r.URL.Path, "/roles"):
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/admin/users/"), "/roles")
		h.updateUserRoles(w, r, id)
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/users/") && strings.HasSuffix(r.URL.Path, "/status"):
		user, _ := identity.UserFromContext(r.Context())
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/admin/users/"), "/status")
		if !isUUID(id) {
			http.Error(w, `{"error":"invalid_user_id"}`, 400)
			return
		}
		if id == user.ID {
			http.Error(w, `{"error":"cannot_change_own_status"}`, 409)
			return
		}
		raw, readErr := io.ReadAll(http.MaxBytesReader(w, r.Body, 1024))
		if readErr != nil {
			http.Error(w, `{"error":"invalid_user_status"}`, 400)
			return
		}
		status, parseErr := parseAdminUserStatus(raw)
		if parseErr != nil {
			http.Error(w, `{"error":"invalid_user_status"}`, 400)
			return
		}
		tx, err := h.DB.BeginTx(r.Context(), nil)
		if err != nil {
			http.Error(w, `{"error":"user_status_update_failed"}`, 500)
			return
		}
		defer tx.Rollback()
		res, err := tx.ExecContext(r.Context(), `UPDATE momken.users SET status=$2,updated_at=now() WHERE id=$1::uuid AND status <> 'deleted'`, id, status)
		if err != nil {
			http.Error(w, `{"error":"user_status_update_failed"}`, 500)
			return
		}
		n, err := res.RowsAffected()
		if err != nil {
			http.Error(w, `{"error":"user_status_update_failed"}`, 500)
			return
		}
		if n == 0 {
			http.Error(w, `{"error":"user_not_found"}`, 404)
			return
		}
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,$2,'user',$3)`, user.ID, "user_status_"+status, id); err != nil {
			http.Error(w, `{"error":"user_status_update_failed"}`, 500)
			return
		}
		if err = tx.Commit(); err != nil {
			http.Error(w, `{"error":"user_status_update_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]string{"id": id, "status": status})
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/overview":
		var users, patients, records, medicines, activeSources, pendingImports, audit24h int64
		user, _ := identity.UserFromContext(r.Context())
		demoOnly := isDemoAgentRequest(r)
		queries := []struct {
			query string
			dest  *int64
		}{
			{`SELECT count(*) FROM momken.users WHERE status='active' AND (NOT $1::boolean OR phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND $2::uuid IS NOT NULL`, &users},
			{`SELECT count(*) FROM momken.patient_profiles p JOIN momken.users u ON u.id=p.user_id WHERE (NOT $1::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND $2::uuid IS NOT NULL`, &patients},
			{`SELECT count(*) FROM momken.medical_records mr JOIN momken.users u ON u.id=mr.patient_id WHERE (NOT $1::boolean OR u.phone_e164 IN ` + demoSyntheticPhonesSQL + `) AND $2::uuid IS NOT NULL`, &records},
			{`SELECT count(*) FROM momken.drug_products WHERE $1::boolean IS NOT NULL AND $2::uuid IS NOT NULL`, &medicines},
			{`SELECT count(*) FROM momken.drug_reference_sources WHERE active=TRUE AND $1::boolean IS NOT NULL AND $2::uuid IS NOT NULL`, &activeSources},
			{`SELECT count(*) FROM momken.drug_import_batches WHERE status='pending_review' AND $1::boolean IS NOT NULL AND $2::uuid IS NOT NULL`, &pendingImports},
			{`SELECT count(*) FROM momken.audit_events WHERE occurred_at >= now() - interval '24 hours' AND (NOT $1::boolean OR actor_id=$2::uuid)`, &audit24h},
		}
		for index, q := range queries {
			if err := h.DB.QueryRowContext(r.Context(), q.query, demoOnly, user.ID).Scan(q.dest); err != nil {
				log.Printf("admin overview metric query %d failed: %v", index, err)
				http.Error(w, `{"error":"admin_overview_failed"}`, http.StatusInternalServerError)
				return
			}
		}
		rows, err := h.DB.QueryContext(r.Context(), `SELECT event_id::text,action,resource_type,COALESCE(resource_id,''),occurred_at FROM momken.audit_events WHERE (NOT $1::boolean OR actor_id=$2::uuid) ORDER BY occurred_at DESC LIMIT 8`, demoOnly, user.ID)
		if err != nil {
			log.Printf("admin overview activity query failed: %v", err)
			http.Error(w, `{"error":"admin_overview_failed"}`, http.StatusInternalServerError)
			return
		}
		defer rows.Close()
		activity := []map[string]any{}
		for rows.Next() {
			var eventID, action, resourceType, resourceID string
			var occurredAt time.Time
			if err := rows.Scan(&eventID, &action, &resourceType, &resourceID, &occurredAt); err != nil {
				http.Error(w, `{"error":"admin_overview_failed"}`, http.StatusInternalServerError)
				return
			}
			activity = append(activity, map[string]any{"id": eventID, "action": action, "resource_type": resourceType, "resource_id": resourceID, "occurred_at": occurredAt})
		}
		if err := rows.Err(); err != nil {
			http.Error(w, `{"error":"admin_overview_failed"}`, http.StatusInternalServerError)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]any{"metrics": map[string]int64{"active_users": users, "patient_profiles": patients, "medical_records": records, "medicines": medicines, "active_sources": activeSources, "pending_imports": pendingImports, "audit_events_24h": audit24h}, "recent_activity": activity})
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/drugs/sources":
		rows, err := h.DB.QueryContext(r.Context(), `SELECT id::text,source_name,base_url,COALESCE(country_code,''),trust_level,active,source_version,last_checked_at,reviewed_at,notes,verification_evidence_url,verification_notes FROM momken.drug_reference_sources ORDER BY country_code,source_name`)
		if err != nil {
			http.Error(w, `{"error":"source_list_failed"}`, 500)
			return
		}
		defer rows.Close()
		out := []map[string]any{}
		for rows.Next() {
			var id, name, url, country, trust, version, notes, evidenceURL, verificationNotes string
			var active bool
			var checked, reviewed sql.NullTime
			if err = rows.Scan(&id, &name, &url, &country, &trust, &active, &version, &checked, &reviewed, &notes, &evidenceURL, &verificationNotes); err != nil {
				http.Error(w, `{"error":"source_list_failed"}`, 500)
				return
			}
			out = append(out, map[string]any{"id": id, "name": name, "base_url": url, "country_code": strings.TrimSpace(country), "trust_level": trust, "active": active, "source_version": version, "last_checked_at": checked, "reviewed_at": reviewed, "notes": notes, "verification_evidence_url": evidenceURL, "verification_notes": verificationNotes})
		}
		if err = rows.Err(); err != nil {
			http.Error(w, `{"error":"source_list_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(out)
	case r.Method == http.MethodGet && r.URL.Path == "/v1/admin/drugs/imports":
		rows, err := h.DB.QueryContext(r.Context(), `SELECT b.id::text,s.source_name,b.country_code,b.source_version,b.checksum_sha256,b.status,b.created_at,b.reviewed_at,b.imported_at,b.rejection_reason,jsonb_array_length(b.payload->'products') FROM momken.drug_import_batches b JOIN momken.drug_reference_sources s ON s.id=b.source_id ORDER BY b.created_at DESC LIMIT 200`)
		if err != nil {
			http.Error(w, `{"error":"import_list_failed"}`, 500)
			return
		}
		defer rows.Close()
		out := []map[string]any{}
		for rows.Next() {
			var id, source, country, version, checksum, status, reason string
			var created sql.NullTime
			var reviewed, imported sql.NullTime
			var count int
			if err = rows.Scan(&id, &source, &country, &version, &checksum, &status, &created, &reviewed, &imported, &reason, &count); err != nil {
				http.Error(w, `{"error":"import_list_failed"}`, 500)
				return
			}
			out = append(out, map[string]any{"id": id, "source": source, "country_code": strings.TrimSpace(country), "source_version": version, "checksum_sha256": checksum, "status": status, "created_at": created, "reviewed_at": reviewed, "imported_at": imported, "rejection_reason": reason, "product_count": count})
		}
		if err = rows.Err(); err != nil {
			http.Error(w, `{"error":"import_list_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(out)
	case r.Method == http.MethodGet && strings.HasPrefix(r.URL.Path, "/v1/admin/drugs/imports/"):
		id, err := parseImportBatchID(strings.TrimPrefix(r.URL.Path, "/v1/admin/drugs/imports/"))
		if err != nil {
			http.Error(w, `{"error":"invalid_import_id"}`, 400)
			return
		}
		var source, country, version, checksum, status, reason string
		var payload []byte
		err = h.DB.QueryRowContext(r.Context(), `SELECT s.source_name,b.country_code,b.source_version,b.checksum_sha256,b.status,b.rejection_reason,b.payload FROM momken.drug_import_batches b JOIN momken.drug_reference_sources s ON s.id=b.source_id WHERE b.id=$1::uuid`, id).Scan(&source, &country, &version, &checksum, &status, &reason, &payload)
		if errors.Is(err, sql.ErrNoRows) {
			http.Error(w, `{"error":"import_not_found"}`, 404)
			return
		}
		if err != nil {
			http.Error(w, `{"error":"import_detail_failed"}`, 500)
			return
		}
		var decoded ImportPayload
		if json.Unmarshal(payload, &decoded) != nil {
			http.Error(w, `{"error":"import_payload_corrupt"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]any{"id": id, "source": source, "country_code": country, "source_version": version, "checksum_sha256": checksum, "status": status, "rejection_reason": reason, "products": decoded.Products})
	case r.Method == http.MethodPost && r.URL.Path == "/v1/admin/drugs/imports":
		user, _ := identity.UserFromContext(r.Context())
		body, err := io.ReadAll(http.MaxBytesReader(w, r.Body, 5<<20))
		if err != nil {
			http.Error(w, `{"error":"payload_too_large_or_invalid"}`, 413)
			return
		}
		in, checksum, err := parseImportSubmission(body)
		if err != nil {
			http.Error(w, `{"error":"invalid_import_submission","detail":"`+strings.ReplaceAll(strings.ReplaceAll(err.Error(), `"`, ``), "\\", "")+`"}`, 422)
			return
		}
		var sourceBaseURL string
		err = h.DB.QueryRowContext(r.Context(), `SELECT base_url FROM momken.drug_reference_sources WHERE id=$1::uuid AND country_code=$2 AND active=TRUE AND reviewed_at IS NOT NULL AND trust_level IN ('national_regulator','government','recognized_reference')`, in.SourceID, strings.ToUpper(in.CountryCode)).Scan(&sourceBaseURL)
		if errors.Is(err, sql.ErrNoRows) {
			http.Error(w, `{"error":"source_not_found_or_inactive_for_country"}`, 404)
			return
		}
		if err != nil {
			http.Error(w, `{"error":"source_lookup_failed"}`, 500)
			return
		}
		var importPayload ImportPayload
		if err = json.Unmarshal(in.Payload, &importPayload); err != nil {
			http.Error(w, `{"error":"invalid_import_submission"}`, 422)
			return
		}
		if err = validateImportSourceReferences(importPayload, sourceBaseURL); err != nil {
			http.Error(w, `{"error":"invalid_import_source_reference"}`, 422)
			return
		}
		var id string
		err = h.DB.QueryRowContext(r.Context(), `INSERT INTO momken.drug_import_batches(source_id,country_code,source_version,checksum_sha256,payload,created_by) SELECT id,$2,$3,$4,$5::jsonb,$6 FROM momken.drug_reference_sources WHERE id=$1::uuid AND country_code=$2 AND active=TRUE AND reviewed_at IS NOT NULL AND trust_level IN ('national_regulator','government','recognized_reference') RETURNING id::text`, in.SourceID, strings.ToUpper(in.CountryCode), in.SourceVersion, checksum, string(in.Payload), user.ID).Scan(&id)
		if errors.Is(err, sql.ErrNoRows) {
			http.Error(w, `{"error":"source_not_found_or_inactive_for_country"}`, 404)
			return
		}
		if err != nil {
			http.Error(w, `{"error":"import_stage_failed"}`, 500)
			return
		}
		w.WriteHeader(202)
		_ = json.NewEncoder(w).Encode(map[string]any{"id": id, "status": "pending_review", "checksum_sha256": checksum, "message": "Staged only; no medicines are searchable until reviewed and imported."})
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/drugs/imports/") && strings.HasSuffix(r.URL.Path, "/approve"):
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/admin/drugs/imports/"), "/approve")
		if len(id) != 36 {
			http.Error(w, `{"error":"invalid_import_id"}`, 400)
			return
		}
		if err := h.approveImport(r, id); err != nil {
			status := 500
			if errors.Is(err, sql.ErrNoRows) {
				status = 404
			}
			if strings.Contains(err.Error(), "invalid import") {
				status = 422
			}
			http.Error(w, `{"error":"import_approval_failed","detail":"`+strings.ReplaceAll(err.Error(), "\"", "")+`"}`, status)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]string{"id": id, "status": "imported"})
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/drugs/imports/") && strings.HasSuffix(r.URL.Path, "/reject"):
		user, _ := identity.UserFromContext(r.Context())
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/admin/drugs/imports/"), "/reject")
		if !isUUID(id) {
			http.Error(w, `{"error":"invalid_import_id"}`, 400)
			return
		}
		raw, readErr := io.ReadAll(http.MaxBytesReader(w, r.Body, 4096))
		var in struct {
			Reason string `json:"reason"`
		}
		if readErr != nil || strictAdminDecode(raw, &in) != nil || strings.TrimSpace(in.Reason) == "" || len(in.Reason) > 1000 {
			http.Error(w, `{"error":"rejection_reason_required"}`, 400)
			return
		}
		in.Reason = strings.TrimSpace(in.Reason)
		tx, err := h.DB.BeginTx(r.Context(), nil)
		if err != nil {
			http.Error(w, `{"error":"import_rejection_failed"}`, 500)
			return
		}
		defer tx.Rollback()
		res, err := tx.ExecContext(r.Context(), `UPDATE momken.drug_import_batches SET status='rejected',reviewed_by=$2,reviewed_at=now(),rejection_reason=$3 WHERE id=$1::uuid AND status='pending_review'`, id, user.ID, in.Reason)
		if err != nil {
			http.Error(w, `{"error":"import_rejection_failed"}`, 500)
			return
		}
		n, err := res.RowsAffected()
		if err != nil {
			http.Error(w, `{"error":"import_rejection_failed"}`, 500)
			return
		}
		if n == 0 {
			http.Error(w, `{"error":"pending_import_not_found"}`, 404)
			return
		}
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'drug_import_rejected','drug_import_batch',$2)`, user.ID, id); err != nil {
			http.Error(w, `{"error":"import_rejection_failed"}`, 500)
			return
		}
		if err = tx.Commit(); err != nil {
			http.Error(w, `{"error":"import_rejection_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]string{"id": id, "status": "rejected"})
	case r.Method == http.MethodPatch && strings.HasPrefix(r.URL.Path, "/v1/admin/drugs/sources/") && strings.HasSuffix(r.URL.Path, "/approve"):
		user, _ := identity.UserFromContext(r.Context())
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/admin/drugs/sources/"), "/approve")
		if !isUUID(id) {
			http.Error(w, `{"error":"invalid_source_id"}`, 400)
			return
		}
		body, readErr := io.ReadAll(http.MaxBytesReader(w, r.Body, 8192))
		if readErr != nil {
			http.Error(w, `{"error":"invalid_source_approval"}`, 400)
			return
		}
		approval, parseErr := parseSourceApproval(body)
		if parseErr != nil {
			http.Error(w, `{"error":"source_verification_required"}`, 422)
			return
		}
		tx, err := h.DB.BeginTx(r.Context(), nil)
		if err != nil {
			http.Error(w, `{"error":"source_approval_failed"}`, 500)
			return
		}
		defer tx.Rollback()
		res, err := tx.ExecContext(r.Context(), `UPDATE momken.drug_reference_sources SET active=TRUE,verification_evidence_url=$3,verification_notes=$4,reviewed_by=$2,reviewed_at=now(),last_checked_at=now() WHERE id=$1::uuid AND trust_level IN ('national_regulator','government','recognized_reference')`, id, user.ID, approval.EvidenceURL, approval.Notes)
		if err != nil {
			http.Error(w, `{"error":"source_approval_failed"}`, 500)
			return
		}
		n, err := res.RowsAffected()
		if err != nil {
			http.Error(w, `{"error":"source_approval_failed"}`, 500)
			return
		}
		if n == 0 {
			http.Error(w, `{"error":"source_not_found"}`, 404)
			return
		}
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'drug_source_activated','drug_reference_source',$2)`, user.ID, id); err != nil {
			http.Error(w, `{"error":"source_approval_failed"}`, 500)
			return
		}
		if err = tx.Commit(); err != nil {
			http.Error(w, `{"error":"source_approval_failed"}`, 500)
			return
		}
		_ = json.NewEncoder(w).Encode(map[string]string{"id": id, "status": "approved_active"})
	default:
		http.Error(w, `{"error":"not_found"}`, 404)
	}
}

func (h AdminHandler) approveImport(r *http.Request, id string) error {
	tx, err := h.DB.BeginTx(r.Context(), nil)
	if err != nil {
		return err
	}
	defer tx.Rollback()
	var sourceID, country, version, status string
	var raw []byte
	err = tx.QueryRowContext(r.Context(), `SELECT b.source_id::text,b.country_code,b.source_version,b.status,b.payload FROM momken.drug_import_batches b JOIN momken.drug_reference_sources s ON s.id=b.source_id AND s.country_code=b.country_code WHERE b.id=$1::uuid AND s.active=TRUE AND s.reviewed_at IS NOT NULL AND s.trust_level IN ('national_regulator','government','recognized_reference') FOR UPDATE OF b`, id).Scan(&sourceID, &country, &version, &status, &raw)
	if err != nil {
		return err
	}
	if status != "pending_review" {
		return errors.New("invalid import status")
	}
	var payload ImportPayload
	if json.Unmarshal(raw, &payload) != nil {
		return errors.New("invalid import payload")
	}
	if err = ValidateImportPayload(payload); err != nil {
		return fmt.Errorf("invalid import: %w", err)
	}
	for _, p := range payload.Products {
		var manufacturer any
		if strings.TrimSpace(p.Manufacturer) != "" {
			err = tx.QueryRowContext(r.Context(), `INSERT INTO momken.drug_manufacturers(name_en,country_code) VALUES($1,$2) ON CONFLICT DO NOTHING RETURNING id`, p.Manufacturer, country).Scan(&manufacturer)
			if err != nil {
				var mid string
				err = tx.QueryRowContext(r.Context(), `SELECT id FROM momken.drug_manufacturers WHERE lower(name_en)=lower($1) AND country_code=$2 LIMIT 1`, p.Manufacturer, country).Scan(&mid)
				if err != nil {
					return err
				}
				manufacturer = mid
			}
		}
		var productID string
		err = tx.QueryRowContext(r.Context(), `INSERT INTO momken.drug_products(brand_name_en,generic_name_en,dosage_form,route,strength,strength_normalized,manufacturer_id,source_name,source_reference,source_id,verified_at) SELECT $1,$2,$3,$4,$5,$6,$7,s.source_name,$8,s.id,now() FROM momken.drug_reference_sources s WHERE s.id=$9::uuid ON CONFLICT(source_id,source_reference) WHERE source_id IS NOT NULL AND source_reference<>'' DO UPDATE SET brand_name_en=EXCLUDED.brand_name_en,generic_name_en=EXCLUDED.generic_name_en,dosage_form=EXCLUDED.dosage_form,route=EXCLUDED.route,strength=EXCLUDED.strength,strength_normalized=EXCLUDED.strength_normalized,manufacturer_id=EXCLUDED.manufacturer_id,source_name=EXCLUDED.source_name,verified_at=now(),updated_at=now() RETURNING id::text`, p.BrandName, p.GenericName, p.Form, p.Route, p.Strength, p.StrengthNormalized, manufacturer, p.SourceReference, sourceID).Scan(&productID)
		if err != nil {
			return err
		}
		for _, ingredient := range p.Ingredients {
			var ingredientID string
			err = tx.QueryRowContext(r.Context(), `INSERT INTO momken.drug_ingredients(inn_en) VALUES($1) ON CONFLICT(lower(inn_en)) DO UPDATE SET inn_en=EXCLUDED.inn_en RETURNING id::text`, ingredient.Name).Scan(&ingredientID)
			if err != nil {
				return err
			}
			if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.drug_product_ingredients(product_id,ingredient_id,amount) VALUES($1::uuid,$2::uuid,$3) ON CONFLICT(product_id,ingredient_id) DO UPDATE SET amount=EXCLUDED.amount`, productID, ingredientID, ingredient.Amount); err != nil {
				return err
			}
		}
		for _, pkg := range p.Packages {
			var existing string
			e := tx.QueryRowContext(r.Context(), `SELECT product_id::text FROM momken.drug_packages WHERE barcode=$1`, pkg.Barcode).Scan(&existing)
			if e == nil && existing != productID {
				return fmt.Errorf("barcode %s already belongs to another product", pkg.Barcode)
			}
			if e != nil && !errors.Is(e, sql.ErrNoRows) {
				return e
			}
			if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.drug_packages(product_id,barcode,pack_size,package_description_en) VALUES($1::uuid,$2,$3,$4) ON CONFLICT(barcode) DO NOTHING`, productID, pkg.Barcode, pkg.PackSize, pkg.Description); err != nil {
				return err
			}
		}
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.drug_country_availability(product_id,country_code,registration_number,supplier_name,availability_status,verified_at) VALUES($1::uuid,$2,$3,$4,'available',now()) ON CONFLICT(product_id,country_code,registration_number) DO UPDATE SET supplier_name=EXCLUDED.supplier_name,availability_status='available',verified_at=now()`, productID, country, p.RegistrationNumber, p.Manufacturer); err != nil {
			return err
		}
	}
	user, _ := identity.UserFromContext(r.Context())
	if _, err = tx.ExecContext(r.Context(), `UPDATE momken.drug_import_batches SET status='imported',reviewed_by=$2,reviewed_at=now(),imported_at=now() WHERE id=$1::uuid`, id, user.ID); err != nil {
		return err
	}
	if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'drug_import_approved','drug_import_batch',$2)`, user.ID, id); err != nil {
		return err
	}
	return tx.Commit()
}
