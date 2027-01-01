package appointments

import (
	"context"
	"database/sql"
	"errors"
	"strings"
	"time"
)

var ErrNotFound = errors.New("not_found")
var ErrSlotUnavailable = errors.New("slot_unavailable")
var ErrInvalidTransition = errors.New("invalid_transition")

type Provider struct {
	ID           string `json:"id"`
	UserID       string `json:"-"`
	DisplayName  string `json:"display_name"`
	Specialty    string `json:"specialty"`
	FacilityName string `json:"facility_name"`
	Location     string `json:"location"`
	Bio          string `json:"bio,omitempty"`
	VisitModes   string `json:"visit_modes"`
}
type Slot struct {
	ID         string    `json:"id"`
	ProviderID string    `json:"provider_id"`
	StartsAt   time.Time `json:"starts_at"`
	EndsAt     time.Time `json:"ends_at"`
	VisitModes string    `json:"visit_modes"`
	Status     string    `json:"status"`
}
type Booking struct {
	ID           string    `json:"id"`
	ProviderID   string    `json:"provider_id"`
	ProviderName string    `json:"provider_name"`
	Specialty    string    `json:"specialty"`
	FacilityName string    `json:"facility_name"`
	Location     string    `json:"location"`
	SlotID       string    `json:"slot_id"`
	StartsAt     time.Time `json:"starts_at"`
	EndsAt       time.Time `json:"ends_at"`
	VisitType    string    `json:"visit_type"`
	VisitMode    string    `json:"visit_mode"`
	Notes        string    `json:"notes,omitempty"`
	Status       string    `json:"status"`
	CreatedAt    time.Time `json:"created_at"`
}
type ProfileInput struct {
	DisplayName  string `json:"display_name"`
	Specialty    string `json:"specialty"`
	FacilityName string `json:"facility_name"`
	Location     string `json:"location"`
	Bio          string `json:"bio"`
	VisitModes   string `json:"visit_modes"`
}
type SlotInput struct {
	StartsAt   time.Time `json:"starts_at"`
	EndsAt     time.Time `json:"ends_at"`
	VisitModes string    `json:"visit_modes"`
}
type BookingInput struct {
	SlotID    string `json:"slot_id"`
	VisitType string `json:"visit_type"`
	VisitMode string `json:"visit_mode"`
	Notes     string `json:"notes"`
}

const bookingSelect = `SELECT b.id::text,b.provider_id::text,p.display_name,p.specialty,p.facility_name,p.location,b.slot_id::text,s.starts_at,s.ends_at,b.visit_type,b.visit_mode,b.notes,b.status,b.created_at FROM momken.appointment_bookings b JOIN momken.provider_profiles p ON p.id=b.provider_id JOIN momken.provider_slots s ON s.id=b.slot_id WHERE b.id::text=$1`

func scanBooking(row *sql.Row) (Booking, error) {
	var v Booking
	err := row.Scan(&v.ID, &v.ProviderID, &v.ProviderName, &v.Specialty, &v.FacilityName, &v.Location, &v.SlotID, &v.StartsAt, &v.EndsAt, &v.VisitType, &v.VisitMode, &v.Notes, &v.Status, &v.CreatedAt)
	return v, err
}

type Store interface {
	ListProviders(context.Context, string, string) ([]Provider, error)
	GetProvider(context.Context, string) (Provider, error)
	GetProviderForUser(context.Context, string) (Provider, error)
	UpsertProvider(context.Context, string, ProfileInput) (Provider, error)
	ListSlots(context.Context, string, time.Time, time.Time) ([]Slot, error)
	CreateSlot(context.Context, string, SlotInput) (Slot, error)
	ListClinicianSlots(context.Context, string, time.Time, time.Time) ([]Slot, error)
	UpdateSlot(context.Context, string, string, SlotInput) (Slot, error)
	BlockSlot(context.Context, string, string) (Slot, error)
	CreateBooking(context.Context, string, BookingInput) (Booking, error)
	ListBookings(context.Context, string, bool) ([]Booking, error)
	TransitionBooking(context.Context, string, string, string, string) (Booking, error)
}
type SQLStore struct{ DB *sql.DB }

func CanTransition(from, to string) bool {
	return CanTransitionForActor("clinician", from, to)
}

func CanTransitionForActor(actor, from, to string) bool {
	switch actor {
	case "patient":
		return (from == "requested" || from == "confirmed") && to == "cancelled"
	case "clinician", "provider_admin":
		switch from {
		case "requested":
			return to == "confirmed" || to == "rejected" || to == "cancelled"
		case "confirmed":
			return to == "completed" || to == "cancelled" || to == "no_show"
		}
	}
	return false
}
func modesSubset(requested, offered string) bool {
	if !validModes(requested) || !validModes(offered) {
		return false
	}
	for _, mode := range strings.Split(requested, ",") {
		if !SlotOffersMode(offered, strings.TrimSpace(mode)) {
			return false
		}
	}
	return true
}
func SlotOffersMode(offered, requested string) bool {
	if requested != "in-person" && requested != "video" && requested != "phone" {
		return false
	}
	for _, mode := range strings.Split(offered, ",") {
		if strings.TrimSpace(mode) == requested {
			return true
		}
	}
	return false
}
func validateProfile(v ProfileInput) error {
	if strings.TrimSpace(v.DisplayName) == "" || len(v.DisplayName) > 160 || strings.TrimSpace(v.Specialty) == "" || len(v.Specialty) > 120 || strings.TrimSpace(v.FacilityName) == "" || len(v.FacilityName) > 160 || strings.TrimSpace(v.Location) == "" || len(v.Location) > 240 || len(v.Bio) > 1000 {
		return errors.New("invalid_profile")
	}
	if !validModes(v.VisitModes) {
		return errors.New("invalid_visit_modes")
	}
	return nil
}
func validModes(value string) bool {
	seen := map[string]bool{}
	for _, m := range strings.Split(value, ",") {
		m = strings.TrimSpace(m)
		if (m != "in-person" && m != "video" && m != "phone") || seen[m] {
			return false
		}
		seen[m] = true
	}
	return len(seen) > 0
}
func validateSlot(v SlotInput) error {
	now := time.Now()
	if v.StartsAt.Before(now.Add(5*time.Minute)) || !v.EndsAt.After(v.StartsAt) || v.EndsAt.Sub(v.StartsAt) > 4*time.Hour || len(v.VisitModes) > 32 || !validModes(v.VisitModes) {
		return errors.New("invalid_slot")
	}
	return nil
}
func validateBooking(v BookingInput) error {
	if v.SlotID == "" || len(v.SlotID) > 64 || (v.VisitType != "consultation" && v.VisitType != "follow-up" && v.VisitType != "checkup") || len(v.Notes) > 1000 {
		return errors.New("invalid_booking")
	}
	if v.VisitMode != "in-person" && v.VisitMode != "video" && v.VisitMode != "phone" {
		return errors.New("invalid_booking")
	}
	return nil
}
func (s SQLStore) ListProviders(ctx context.Context, search, location string) ([]Provider, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT id::text,display_name,specialty,facility_name,location,bio,visit_modes FROM momken.provider_profiles WHERE is_published=true AND ($1='' OR display_name ILIKE '%'||$1||'%' OR specialty ILIKE '%'||$1||'%' OR facility_name ILIKE '%'||$1||'%') AND ($2='' OR location ILIKE '%'||$2||'%') ORDER BY display_name LIMIT 100`, strings.TrimSpace(search), strings.TrimSpace(location))
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Provider{}
	for rows.Next() {
		var v Provider
		if err := rows.Scan(&v.ID, &v.DisplayName, &v.Specialty, &v.FacilityName, &v.Location, &v.Bio, &v.VisitModes); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) GetProvider(ctx context.Context, id string) (Provider, error) {
	var v Provider
	err := s.DB.QueryRowContext(ctx, `SELECT id::text,display_name,specialty,facility_name,location,bio,visit_modes FROM momken.provider_profiles WHERE id::text=$1 AND is_published=true`, id).Scan(&v.ID, &v.DisplayName, &v.Specialty, &v.FacilityName, &v.Location, &v.Bio, &v.VisitModes)
	if errors.Is(err, sql.ErrNoRows) {
		return v, ErrNotFound
	}
	return v, err
}
func (s SQLStore) GetProviderForUser(ctx context.Context, uid string) (Provider, error) {
	var v Provider
	err := s.DB.QueryRowContext(ctx, `SELECT id::text,display_name,specialty,facility_name,location,bio,visit_modes FROM momken.provider_profiles WHERE user_id=$1`, uid).Scan(&v.ID, &v.DisplayName, &v.Specialty, &v.FacilityName, &v.Location, &v.Bio, &v.VisitModes)
	if errors.Is(err, sql.ErrNoRows) {
		return v, ErrNotFound
	}
	return v, err
}
func (s SQLStore) UpsertProvider(ctx context.Context, uid string, in ProfileInput) (Provider, error) {
	var v Provider
	err := s.DB.QueryRowContext(ctx, `INSERT INTO momken.provider_profiles(user_id,display_name,specialty,facility_name,location,bio,visit_modes,is_published) VALUES($1,$2,$3,$4,$5,$6,$7,true) ON CONFLICT(user_id) DO UPDATE SET display_name=EXCLUDED.display_name,specialty=EXCLUDED.specialty,facility_name=EXCLUDED.facility_name,location=EXCLUDED.location,bio=EXCLUDED.bio,visit_modes=EXCLUDED.visit_modes,is_published=true,updated_at=now() RETURNING id::text,display_name,specialty,facility_name,location,bio,visit_modes`, uid, strings.TrimSpace(in.DisplayName), strings.TrimSpace(in.Specialty), strings.TrimSpace(in.FacilityName), strings.TrimSpace(in.Location), strings.TrimSpace(in.Bio), in.VisitModes).Scan(&v.ID, &v.DisplayName, &v.Specialty, &v.FacilityName, &v.Location, &v.Bio, &v.VisitModes)
	return v, err
}
func (s SQLStore) ListSlots(ctx context.Context, provider string, from, to time.Time) ([]Slot, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT id::text,provider_id::text,starts_at,ends_at,visit_modes,status FROM momken.provider_slots WHERE provider_id::text=$1 AND status='available' AND starts_at >= $2 AND starts_at < $3 ORDER BY starts_at LIMIT 300`, provider, from, to)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Slot{}
	for rows.Next() {
		var v Slot
		if err := rows.Scan(&v.ID, &v.ProviderID, &v.StartsAt, &v.EndsAt, &v.VisitModes, &v.Status); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) CreateSlot(ctx context.Context, uid string, in SlotInput) (Slot, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Slot{}, err
	}
	defer tx.Rollback()
	var provider, providerModes string
	err = tx.QueryRowContext(ctx, `SELECT id::text,visit_modes FROM momken.provider_profiles WHERE user_id=$1 AND is_published=true FOR UPDATE`, uid).Scan(&provider, &providerModes)
	if errors.Is(err, sql.ErrNoRows) {
		return Slot{}, ErrNotFound
	}
	if err != nil {
		return Slot{}, err
	}
	if !modesSubset(in.VisitModes, providerModes) {
		return Slot{}, errors.New("invalid_slot_modes")
	}
	var overlap bool
	err = tx.QueryRowContext(ctx, `SELECT EXISTS(SELECT 1 FROM momken.provider_slots WHERE provider_id=$1::uuid AND status IN ('available','booked') AND starts_at < $3 AND ends_at > $2)`, provider, in.StartsAt, in.EndsAt).Scan(&overlap)
	if err != nil {
		return Slot{}, err
	}
	if overlap {
		return Slot{}, ErrSlotUnavailable
	}
	var v Slot
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.provider_slots(provider_id,starts_at,ends_at,visit_modes) VALUES($1,$2,$3,$4) RETURNING id::text,provider_id::text,starts_at,ends_at,visit_modes,status`, provider, in.StartsAt, in.EndsAt, in.VisitModes).Scan(&v.ID, &v.ProviderID, &v.StartsAt, &v.EndsAt, &v.VisitModes, &v.Status)
	if err != nil {
		return v, err
	}
	return v, tx.Commit()
}
func (s SQLStore) CreateBooking(ctx context.Context, patient string, in BookingInput) (Booking, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Booking{}, err
	}
	defer tx.Rollback()
	var slot Slot
	err = tx.QueryRowContext(ctx, `SELECT id::text,provider_id::text,starts_at,ends_at,visit_modes FROM momken.provider_slots WHERE id::text=$1 AND status='available' FOR UPDATE`, in.SlotID).Scan(&slot.ID, &slot.ProviderID, &slot.StartsAt, &slot.EndsAt, &slot.VisitModes)
	if errors.Is(err, sql.ErrNoRows) {
		return Booking{}, ErrSlotUnavailable
	}
	if err != nil {
		return Booking{}, err
	}
	if !slot.StartsAt.After(time.Now()) || !SlotOffersMode(slot.VisitModes, in.VisitMode) {
		return Booking{}, ErrSlotUnavailable
	}
	var v Booking
	err = tx.QueryRowContext(ctx, `INSERT INTO momken.appointment_bookings(patient_id,provider_id,slot_id,visit_type,visit_mode,notes,status) VALUES($1,$2,$3,$4,$5,$6,'requested') RETURNING id::text,provider_id::text,slot_id::text,visit_type,visit_mode,notes,status,created_at`, patient, slot.ProviderID, slot.ID, in.VisitType, in.VisitMode, strings.TrimSpace(in.Notes)).Scan(&v.ID, &v.ProviderID, &v.SlotID, &v.VisitType, &v.VisitMode, &v.Notes, &v.Status, &v.CreatedAt)
	if err != nil {
		return v, err
	}
	_, err = tx.ExecContext(ctx, `UPDATE momken.provider_slots SET status='booked' WHERE id=$1`, slot.ID)
	if err != nil {
		return v, err
	}
	v, err = scanBooking(tx.QueryRowContext(ctx, bookingSelect, v.ID))
	if err != nil {
		return Booking{}, err
	}
	return v, tx.Commit()
}
func (s SQLStore) ListBookings(ctx context.Context, uid string, clinician bool) ([]Booking, error) {
	owner := "patient_id"
	if clinician {
		owner = "provider_id"
	}
	query := `SELECT b.id::text,b.provider_id::text,p.display_name,p.specialty,p.facility_name,p.location,b.slot_id::text,s.starts_at,s.ends_at,b.visit_type,b.visit_mode,b.notes,b.status,b.created_at FROM momken.appointment_bookings b JOIN momken.provider_profiles p ON p.id=b.provider_id JOIN momken.provider_slots s ON s.id=b.slot_id WHERE b.` + owner + `=(SELECT ` + map[bool]string{true: "id", false: "id"}[clinician] + ` FROM momken.` + map[bool]string{true: "provider_profiles", false: "users"}[clinician] + ` WHERE ` + map[bool]string{true: "user_id", false: "id"}[clinician] + `=$1) ORDER BY s.starts_at DESC LIMIT 200`
	rows, err := s.DB.QueryContext(ctx, query, uid)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Booking{}
	for rows.Next() {
		var v Booking
		if err := rows.Scan(&v.ID, &v.ProviderID, &v.ProviderName, &v.Specialty, &v.FacilityName, &v.Location, &v.SlotID, &v.StartsAt, &v.EndsAt, &v.VisitType, &v.VisitMode, &v.Notes, &v.Status, &v.CreatedAt); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) TransitionBooking(ctx context.Context, uid, actor, id, to string) (Booking, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Booking{}, err
	}
	defer tx.Rollback()
	var v Booking
	var from, slotID string
	var endsAt time.Time
	var query string
	switch actor {
	case "clinician", "provider_admin":
		query = `SELECT b.status,b.slot_id::text,s.ends_at FROM momken.appointment_bookings b JOIN momken.provider_profiles p ON p.id=b.provider_id JOIN momken.provider_slots s ON s.id=b.slot_id WHERE b.id::text=$1 AND p.user_id=$2 FOR UPDATE OF b`
	case "patient":
		query = `SELECT b.status,b.slot_id::text,s.ends_at FROM momken.appointment_bookings b JOIN momken.provider_slots s ON s.id=b.slot_id WHERE b.id::text=$1 AND b.patient_id=$2 FOR UPDATE OF b`
	default:
		return Booking{}, ErrInvalidTransition
	}
	err = tx.QueryRowContext(ctx, query, id, uid).Scan(&from, &slotID, &endsAt)
	if errors.Is(err, sql.ErrNoRows) {
		return v, ErrNotFound
	}
	if err != nil {
		return v, err
	}
	if !CanTransitionForActor(actor, from, to) {
		return v, ErrInvalidTransition
	}
	if (to == "completed" || to == "no_show") && endsAt.After(time.Now().UTC()) {
		return v, ErrInvalidTransition
	}
	_, err = tx.ExecContext(ctx, `UPDATE momken.appointment_bookings SET status=$2,updated_at=now() WHERE id::text=$1`, id, to)
	if err != nil {
		return v, err
	}
	if to == "rejected" || to == "cancelled" {
		_, err = tx.ExecContext(ctx, `UPDATE momken.provider_slots SET status='available' WHERE id::text=$1 AND status='booked'`, slotID)
		if err != nil {
			return v, err
		}
	}
	_, err = tx.ExecContext(ctx, `INSERT INTO momken.audit_events(actor_id,action,resource_type,resource_id) VALUES($1,$2,'appointment_booking',$3)`, uid, "appointment_booking.status_changed:"+from+"->"+to+":"+actor, id)
	if err != nil {
		return v, err
	}
	v, err = scanBooking(tx.QueryRowContext(ctx, bookingSelect, id))
	if err != nil {
		return Booking{}, err
	}
	if err = tx.Commit(); err != nil {
		return Booking{}, err
	}
	return v, nil
}

// ListClinicianSlots returns the current provider's own slots, including booked
// and blocked entries, without exposing another provider's schedule.
func (s SQLStore) ListClinicianSlots(ctx context.Context, uid string, from, to time.Time) ([]Slot, error) {
	rows, err := s.DB.QueryContext(ctx, `SELECT s.id::text,s.provider_id::text,s.starts_at,s.ends_at,s.visit_modes,s.status
		FROM momken.provider_slots s JOIN momken.provider_profiles p ON p.id=s.provider_id
		WHERE p.user_id=$1 AND s.starts_at >= $2 AND s.starts_at < $3
		ORDER BY s.starts_at LIMIT 300`, uid, from, to)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Slot{}
	for rows.Next() {
		var v Slot
		if err := rows.Scan(&v.ID, &v.ProviderID, &v.StartsAt, &v.EndsAt, &v.VisitModes, &v.Status); err != nil {
			return nil, err
		}
		out = append(out, v)
	}
	return out, rows.Err()
}

func (s SQLStore) UpdateSlot(ctx context.Context, uid, id string, in SlotInput) (Slot, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Slot{}, err
	}
	defer tx.Rollback()
	var provider, providerModes string
	err = tx.QueryRowContext(ctx, `SELECT id::text,visit_modes FROM momken.provider_profiles WHERE user_id=$1 AND is_published=true FOR UPDATE`, uid).Scan(&provider, &providerModes)
	if errors.Is(err, sql.ErrNoRows) {
		return Slot{}, ErrNotFound
	}
	if err != nil {
		return Slot{}, err
	}
	if err := validateSlot(in); err != nil {
		return Slot{}, err
	}
	if !modesSubset(in.VisitModes, providerModes) {
		return Slot{}, errors.New("invalid_slot_modes")
	}
	var current Slot
	err = tx.QueryRowContext(ctx, `SELECT id::text,provider_id::text,starts_at,ends_at,visit_modes,status FROM momken.provider_slots WHERE id::text=$1 AND provider_id=$2::uuid FOR UPDATE`, id, provider).Scan(&current.ID, &current.ProviderID, &current.StartsAt, &current.EndsAt, &current.VisitModes, &current.Status)
	if errors.Is(err, sql.ErrNoRows) {
		return Slot{}, ErrNotFound
	}
	if err != nil {
		return Slot{}, err
	}
	if current.Status != "available" {
		return Slot{}, ErrSlotUnavailable
	}
	var overlap bool
	err = tx.QueryRowContext(ctx, `SELECT EXISTS(SELECT 1 FROM momken.provider_slots WHERE provider_id=$1::uuid AND id::text<>$2 AND status IN ('available','booked') AND starts_at < $4 AND ends_at > $3)`, provider, id, in.StartsAt, in.EndsAt).Scan(&overlap)
	if err != nil {
		return Slot{}, err
	}
	if overlap {
		return Slot{}, ErrSlotUnavailable
	}
	var updated Slot
	err = tx.QueryRowContext(ctx, `UPDATE momken.provider_slots SET starts_at=$2,ends_at=$3,visit_modes=$4 WHERE id::text=$1 RETURNING id::text,provider_id::text,starts_at,ends_at,visit_modes,status`, id, in.StartsAt, in.EndsAt, in.VisitModes).Scan(&updated.ID, &updated.ProviderID, &updated.StartsAt, &updated.EndsAt, &updated.VisitModes, &updated.Status)
	if err != nil {
		return Slot{}, err
	}
	return updated, tx.Commit()
}

func (s SQLStore) BlockSlot(ctx context.Context, uid, id string) (Slot, error) {
	tx, err := s.DB.BeginTx(ctx, nil)
	if err != nil {
		return Slot{}, err
	}
	defer tx.Rollback()
	var provider string
	err = tx.QueryRowContext(ctx, `SELECT id::text FROM momken.provider_profiles WHERE user_id=$1 AND is_published=true FOR UPDATE`, uid).Scan(&provider)
	if errors.Is(err, sql.ErrNoRows) {
		return Slot{}, ErrNotFound
	}
	if err != nil {
		return Slot{}, err
	}
	var v Slot
	err = tx.QueryRowContext(ctx, `SELECT id::text,provider_id::text,starts_at,ends_at,visit_modes,status FROM momken.provider_slots WHERE id::text=$1 AND provider_id=$2::uuid FOR UPDATE`, id, provider).Scan(&v.ID, &v.ProviderID, &v.StartsAt, &v.EndsAt, &v.VisitModes, &v.Status)
	if errors.Is(err, sql.ErrNoRows) {
		return Slot{}, ErrNotFound
	}
	if err != nil {
		return Slot{}, err
	}
	if v.Status != "available" {
		return Slot{}, ErrSlotUnavailable
	}
	err = tx.QueryRowContext(ctx, `UPDATE momken.provider_slots SET status='blocked' WHERE id::text=$1 RETURNING status`, id).Scan(&v.Status)
	if err != nil {
		return Slot{}, err
	}
	return v, tx.Commit()
}
