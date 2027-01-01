package drugs

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"sort"
	"strings"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

var allowedAdminRoles = map[string]bool{
	"patient": true, "caregiver": true, "clinician": true,
	"provider_admin": true, "platform_admin": true,
}

func parseAdminRoles(body []byte) ([]string, error) {
	var in struct {
		Roles []string `json:"roles"`
	}
	if err := strictAdminDecode(body, &in); err != nil || in.Roles == nil {
		return nil, errors.New("roles must be an array")
	}
	if len(in.Roles) == 0 || len(in.Roles) > len(allowedAdminRoles) {
		return nil, errors.New("at least one valid role is required")
	}
	seen := map[string]bool{}
	for i, role := range in.Roles {
		role = strings.TrimSpace(role)
		if !allowedAdminRoles[role] || seen[role] {
			return nil, errors.New("unknown or duplicate role")
		}
		seen[role] = true
		in.Roles[i] = role
	}
	sort.Strings(in.Roles)
	return in.Roles, nil
}

func sameAdminRoles(a, b []string) bool {
	if len(a) != len(b) {
		return false
	}
	aa, bb := append([]string(nil), a...), append([]string(nil), b...)
	sort.Strings(aa)
	sort.Strings(bb)
	for i := range aa {
		if aa[i] != bb[i] {
			return false
		}
	}
	return true
}

func containsRole(roles []string, target string) bool {
	for _, role := range roles {
		if role == target {
			return true
		}
	}
	return false
}

func (h AdminHandler) updateUserRoles(w http.ResponseWriter, r *http.Request, id string) {
	actor, _ := identity.UserFromContext(r.Context())
	if !isUUID(id) {
		http.Error(w, `{"error":"invalid_user_id"}`, 400)
		return
	}
	raw, err := io.ReadAll(http.MaxBytesReader(w, r.Body, 4096))
	if err != nil {
		http.Error(w, `{"error":"invalid_roles_payload"}`, 400)
		return
	}
	roles, err := parseAdminRoles(raw)
	if err != nil {
		http.Error(w, `{"error":"invalid_roles_payload"}`, 400)
		return
	}

	tx, err := h.DB.BeginTx(r.Context(), nil)
	if err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	defer tx.Rollback()
	if _, err = tx.ExecContext(r.Context(), `SELECT pg_advisory_xact_lock(742019)`); err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	rows, err := tx.QueryContext(r.Context(), `SELECT role FROM momken.user_roles WHERE user_id=$1::uuid ORDER BY role`, id)
	if err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	current := []string{}
	for rows.Next() {
		var role string
		if err = rows.Scan(&role); err != nil {
			rows.Close()
			http.Error(w, `{"error":"role_update_failed"}`, 500)
			return
		}
		current = append(current, role)
	}
	if err = rows.Err(); err != nil {
		rows.Close()
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	rows.Close()
	var exists bool
	if err = tx.QueryRowContext(r.Context(), `SELECT EXISTS(SELECT 1 FROM momken.users WHERE id=$1::uuid AND status <> 'deleted')`, id).Scan(&exists); err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	if !exists {
		http.Error(w, `{"error":"user_not_found"}`, 404)
		return
	}
	if strings.EqualFold(actor.ID, id) && !sameAdminRoles(current, roles) {
		http.Error(w, `{"error":"cannot_change_own_roles"}`, 409)
		return
	}
	if containsRole(current, "platform_admin") && !containsRole(roles, "platform_admin") {
		var admins int
		if err = tx.QueryRowContext(r.Context(), `SELECT count(*) FROM momken.user_roles WHERE role='platform_admin'`).Scan(&admins); err != nil {
			http.Error(w, `{"error":"role_update_failed"}`, 500)
			return
		}
		if admins <= 1 {
			http.Error(w, `{"error":"cannot_remove_last_platform_admin"}`, 409)
			return
		}
	}
	if _, err = tx.ExecContext(r.Context(), `DELETE FROM momken.user_roles WHERE user_id=$1::uuid`, id); err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	for _, role := range roles {
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.user_roles(user_id,role) VALUES($1::uuid,$2)`, id, role); err != nil {
			http.Error(w, `{"error":"role_update_failed"}`, 500)
			return
		}
	}
	if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'user_roles_updated','user',$2)`, actor.ID, id); err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	if err = tx.Commit(); err != nil {
		http.Error(w, `{"error":"role_update_failed"}`, 500)
		return
	}
	_ = json.NewEncoder(w).Encode(map[string]any{"id": id, "roles": roles})
}

func parseAdminUserStatus(body []byte) (string, error) {
	var in struct {
		Status string `json:"status"`
	}
	if err := strictAdminDecode(body, &in); err != nil {
		return "", err
	}
	if in.Status != "active" && in.Status != "suspended" {
		return "", errors.New("invalid user status")
	}
	return in.Status, nil
}
