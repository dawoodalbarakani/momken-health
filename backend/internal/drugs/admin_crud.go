package drugs

import (
	"bytes"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"regexp"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type adminCreateUser struct {
	Phone    string   `json:"phone"`
	FullName string   `json:"full_name"`
	Roles    []string `json:"roles"`
}
type adminUpdatePatient struct {
	FullName    string `json:"full_name"`
	DateOfBirth string `json:"date_of_birth"`
	Sex         string `json:"sex"`
	BloodType   string `json:"blood_type"`
}

var adminE164 = regexp.MustCompile(`^\+[1-9][0-9]{7,14}$`)

func strictAdminDecode(raw []byte, dst any) error {
	d := json.NewDecoder(bytes.NewReader(raw))
	d.DisallowUnknownFields()
	if err := d.Decode(dst); err != nil {
		return err
	}
	if err := d.Decode(&struct{}{}); err != io.EOF {
		return errors.New("extra JSON data")
	}
	return nil
}
func parseCreateAdminUser(raw []byte) (adminCreateUser, error) {
	var in adminCreateUser
	if err := strictAdminDecode(raw, &in); err != nil {
		return in, err
	}
	in.Phone = strings.TrimSpace(in.Phone)
	in.FullName = strings.TrimSpace(in.FullName)
	if !adminE164.MatchString(in.Phone) || len(in.FullName) > 200 {
		return in, errors.New("invalid user fields")
	}
	if in.Roles == nil {
		in.Roles = []string{"patient"}
	}
	b, _ := json.Marshal(map[string]any{"roles": in.Roles})
	roles, err := parseAdminRoles(b)
	if err != nil {
		return in, err
	}
	in.Roles = roles
	return in, nil
}
func parseUpdateAdminPatient(raw []byte) (adminUpdatePatient, error) {
	var in adminUpdatePatient
	if err := strictAdminDecode(raw, &in); err != nil {
		return in, err
	}
	in.FullName = strings.TrimSpace(in.FullName)
	in.DateOfBirth = strings.TrimSpace(in.DateOfBirth)
	in.Sex = strings.TrimSpace(in.Sex)
	in.BloodType = strings.TrimSpace(in.BloodType)
	if in.FullName == "" || len(in.FullName) > 200 || len(in.BloodType) > 20 {
		return in, errors.New("invalid profile")
	}
	if in.DateOfBirth != "" {
		d, err := time.Parse("2006-01-02", in.DateOfBirth)
		if err != nil || d.After(time.Now().UTC().Truncate(24*time.Hour)) {
			return in, errors.New("invalid date")
		}
	}
	if in.Sex != "" && in.Sex != "female" && in.Sex != "male" && in.Sex != "other" && in.Sex != "prefer_not_to_say" {
		return in, errors.New("invalid sex")
	}
	return in, nil
}
func (h AdminHandler) createAdminUser(w http.ResponseWriter, r *http.Request) {
	raw, err := io.ReadAll(http.MaxBytesReader(w, r.Body, 8192))
	if err != nil {
		http.Error(w, `{"error":"invalid_payload"}`, 400)
		return
	}
	in, err := parseCreateAdminUser(raw)
	if err != nil {
		http.Error(w, `{"error":"invalid_payload"}`, 400)
		return
	}
	actor, _ := identity.UserFromContext(r.Context())
	tx, err := h.DB.BeginTx(r.Context(), nil)
	if err != nil {
		http.Error(w, `{"error":"create_failed"}`, 500)
		return
	}
	defer tx.Rollback()
	var id string
	err = tx.QueryRowContext(r.Context(), `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, in.Phone).Scan(&id)
	if err != nil {
		http.Error(w, `{"error":"phone_already_registered_or_create_failed"}`, 409)
		return
	}
	for _, role := range in.Roles {
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.user_roles(user_id,role) VALUES($1::uuid,$2)`, id, role); err != nil {
			http.Error(w, `{"error":"create_failed"}`, 500)
			return
		}
	}
	if in.FullName != "" {
		if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.patient_profiles(user_id,full_name) VALUES($1::uuid,$2)`, id, in.FullName); err != nil {
			http.Error(w, `{"error":"create_failed"}`, 500)
			return
		}
	}
	if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'user_created','user',$2)`, actor.ID, id); err != nil {
		http.Error(w, `{"error":"create_failed"}`, 500)
		return
	}
	if err = tx.Commit(); err != nil {
		http.Error(w, `{"error":"create_failed"}`, 500)
		return
	}
	w.WriteHeader(http.StatusCreated)
	_ = json.NewEncoder(w).Encode(map[string]any{"id": id, "phone": in.Phone, "status": "active", "roles": in.Roles, "full_name": in.FullName})
}
func (h AdminHandler) updateAdminPatient(w http.ResponseWriter, r *http.Request, id string) {
	if !isUUID(id) {
		http.Error(w, `{"error":"invalid_user_id"}`, 400)
		return
	}
	raw, err := io.ReadAll(http.MaxBytesReader(w, r.Body, 8192))
	if err != nil {
		http.Error(w, `{"error":"invalid_payload"}`, 400)
		return
	}
	in, err := parseUpdateAdminPatient(raw)
	if err != nil {
		http.Error(w, `{"error":"invalid_payload"}`, 400)
		return
	}
	actor, _ := identity.UserFromContext(r.Context())
	tx, err := h.DB.BeginTx(r.Context(), nil)
	if err != nil {
		http.Error(w, `{"error":"update_failed"}`, 500)
		return
	}
	defer tx.Rollback()
	var exists bool
	if err = tx.QueryRowContext(r.Context(), `SELECT EXISTS(SELECT 1 FROM momken.users WHERE id=$1::uuid AND status<>'deleted')`, id).Scan(&exists); err != nil {
		http.Error(w, `{"error":"update_failed"}`, 500)
		return
	}
	if !exists {
		http.Error(w, `{"error":"user_not_found"}`, 404)
		return
	}
	_, err = tx.ExecContext(r.Context(), `INSERT INTO momken.patient_profiles(user_id,full_name,date_of_birth,sex,blood_type,updated_at) VALUES($1::uuid,$2,NULLIF($3,'')::date,NULLIF($4,''),NULLIF($5,''),now()) ON CONFLICT(user_id) DO UPDATE SET full_name=EXCLUDED.full_name,date_of_birth=EXCLUDED.date_of_birth,sex=EXCLUDED.sex,blood_type=EXCLUDED.blood_type,updated_at=now()`, id, in.FullName, in.DateOfBirth, in.Sex, in.BloodType)
	if err != nil {
		http.Error(w, `{"error":"update_failed"}`, 400)
		return
	}
	if _, err = tx.ExecContext(r.Context(), `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1::uuid,'patient_profile_updated','patient_profile',$2)`, actor.ID, id); err != nil {
		http.Error(w, `{"error":"update_failed"}`, 500)
		return
	}
	if err = tx.Commit(); err != nil {
		http.Error(w, `{"error":"update_failed"}`, 500)
		return
	}
	_ = json.NewEncoder(w).Encode(map[string]any{"user_id": id, "full_name": in.FullName, "date_of_birth": in.DateOfBirth, "sex": in.Sex, "blood_type": in.BloodType})
}
