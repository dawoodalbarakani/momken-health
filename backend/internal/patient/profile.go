package patient

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type Profile struct {
	UserID                string     `json:"user_id"`
	FullName              string     `json:"full_name"`
	DateOfBirth           string     `json:"date_of_birth"`
	Sex                   string     `json:"sex"`
	BloodType             string     `json:"blood_type"`
	HeightCM              *float64   `json:"height_cm"`
	WeightKG              *float64   `json:"weight_kg"`
	EmergencyContactName  string     `json:"emergency_contact_name"`
	EmergencyContactPhone string     `json:"emergency_contact_phone"`
	Allergies             string     `json:"allergies"`
	Conditions            string     `json:"conditions"`
	UpdatedAt             *time.Time `json:"updated_at,omitempty"`
}
type Store interface {
	Get(context.Context, string) (Profile, error)
	Save(context.Context, Profile) (Profile, error)
}
type SQLStore struct{ DB *sql.DB }

func (s SQLStore) Get(ctx context.Context, id string) (Profile, error) {
	p := Profile{UserID: id}
	err := s.DB.QueryRowContext(ctx, `SELECT full_name,COALESCE(date_of_birth::text,''),COALESCE(sex,''),COALESCE(blood_type,''),height_cm,weight_kg,COALESCE(emergency_contact_name,''),COALESCE(emergency_contact_phone,''),COALESCE(allergies,''),COALESCE(conditions,''),updated_at FROM momken.patient_profiles WHERE user_id=$1`, id).Scan(&p.FullName, &p.DateOfBirth, &p.Sex, &p.BloodType, &p.HeightCM, &p.WeightKG, &p.EmergencyContactName, &p.EmergencyContactPhone, &p.Allergies, &p.Conditions, &p.UpdatedAt)
	if errors.Is(err, sql.ErrNoRows) {
		return p, nil
	}
	return p, err
}
func (s SQLStore) Save(ctx context.Context, p Profile) (Profile, error) {
	err := s.DB.QueryRowContext(ctx, `INSERT INTO momken.patient_profiles(user_id,full_name,date_of_birth,sex,blood_type,height_cm,weight_kg,emergency_contact_name,emergency_contact_phone,allergies,conditions,updated_at) VALUES($1,$2,NULLIF($3,'')::date,NULLIF($4,''),NULLIF($5,''),$6,$7,NULLIF($8,''),NULLIF($9,''),NULLIF($10,''),NULLIF($11,''),now()) ON CONFLICT(user_id) DO UPDATE SET full_name=EXCLUDED.full_name,date_of_birth=EXCLUDED.date_of_birth,sex=EXCLUDED.sex,blood_type=EXCLUDED.blood_type,height_cm=EXCLUDED.height_cm,weight_kg=EXCLUDED.weight_kg,emergency_contact_name=EXCLUDED.emergency_contact_name,emergency_contact_phone=EXCLUDED.emergency_contact_phone,allergies=EXCLUDED.allergies,conditions=EXCLUDED.conditions,updated_at=now() RETURNING updated_at`, p.UserID, p.FullName, p.DateOfBirth, p.Sex, p.BloodType, p.HeightCM, p.WeightKG, p.EmergencyContactName, p.EmergencyContactPhone, p.Allergies, p.Conditions).Scan(&p.UpdatedAt)
	return p, err
}

type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		write(w, 401, map[string]string{"error": "unauthorized"})
		return
	}
	switch r.Method {
	case http.MethodGet:
		p, err := h.Store.Get(r.Context(), user.ID)
		if err != nil {
			write(w, 500, map[string]string{"error": "profile_load_failed"})
			return
		}
		write(w, 200, p)
	case http.MethodPut:
		var in struct {
			FullName              string   `json:"full_name"`
			DateOfBirth           string   `json:"date_of_birth"`
			Sex                   string   `json:"sex"`
			BloodType             string   `json:"blood_type"`
			HeightCM              *float64 `json:"height_cm"`
			WeightKG              *float64 `json:"weight_kg"`
			EmergencyContactName  string   `json:"emergency_contact_name"`
			EmergencyContactPhone string   `json:"emergency_contact_phone"`
			Allergies             string   `json:"allergies"`
			Conditions            string   `json:"conditions"`
		}
		d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024))
		d.DisallowUnknownFields()
		if err := d.Decode(&in); err != nil {
			write(w, 400, map[string]string{"error": "invalid_request"})
			return
		}
		if err := d.Decode(&struct{}{}); err != io.EOF {
			write(w, 400, map[string]string{"error": "invalid_request"})
			return
		}
		p := Profile{UserID: user.ID, FullName: in.FullName, DateOfBirth: in.DateOfBirth, Sex: in.Sex, BloodType: in.BloodType, HeightCM: in.HeightCM, WeightKG: in.WeightKG, EmergencyContactName: in.EmergencyContactName, EmergencyContactPhone: in.EmergencyContactPhone, Allergies: in.Allergies, Conditions: in.Conditions}
		if err := validate(p); err != nil {
			write(w, 400, map[string]string{"error": err.Error()})
			return
		}
		saved, err := h.Store.Save(r.Context(), p)
		if err != nil {
			write(w, 500, map[string]string{"error": "profile_save_failed"})
			return
		}
		write(w, 200, saved)
	default:
		w.Header().Set("Allow", "GET, PUT")
		write(w, 405, map[string]string{"error": "method_not_allowed"})
	}
}
func validate(p Profile) error {
	if len(strings.TrimSpace(p.FullName)) > 160 {
		return errors.New("invalid_full_name")
	}
	if p.DateOfBirth != "" {
		d, e := time.Parse("2006-01-02", p.DateOfBirth)
		if e != nil || d.After(time.Now().UTC()) {
			return errors.New("invalid_date_of_birth")
		}
	}
	if p.Sex != "" && p.Sex != "female" && p.Sex != "male" && p.Sex != "other" && p.Sex != "prefer_not_to_say" {
		return errors.New("invalid_sex")
	}
	if p.HeightCM != nil && (*p.HeightCM < 30 || *p.HeightCM > 260) {
		return errors.New("invalid_height")
	}
	if p.WeightKG != nil && (*p.WeightKG < 1 || *p.WeightKG > 500) {
		return errors.New("invalid_weight")
	}
	if len(p.BloodType) > 3 || len(p.Allergies) > 4000 || len(p.Conditions) > 4000 || len(p.EmergencyContactName) > 160 || len(p.EmergencyContactPhone) > 24 {
		return errors.New("profile_field_too_long")
	}
	return nil
}
func write(w http.ResponseWriter, status int, v any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
