package appointments

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"strings"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	user, ok := identity.UserFromContext(r.Context())
	if !ok {
		writeJSON(w, 401, map[string]string{"error": "unauthorized"})
		return
	}
	parts := strings.Split(strings.Trim(r.URL.Path, "/"), "/")
	if len(parts) < 3 {
		writeJSON(w, 404, map[string]string{"error": "not_found"})
		return
	}
	clinician := parts[1] == "clinician"
	patient := parts[1] == "patient"
	if !clinician && !patient {
		writeJSON(w, 404, map[string]string{"error": "not_found"})
		return
	}
	switch {
	case patient && parts[2] == "providers" && len(parts) == 3 && r.Method == http.MethodGet:
		values := r.URL.Query()
		rows, err := h.Store.ListProviders(r.Context(), values.Get("q"), values.Get("location"))
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "providers_load_failed"})
			return
		}
		writeJSON(w, 200, rows)
	case patient && parts[2] == "providers" && len(parts) == 5 && parts[4] == "slots" && r.Method == http.MethodGet:
		from, err1 := time.Parse(time.RFC3339, r.URL.Query().Get("from"))
		to, err2 := time.Parse(time.RFC3339, r.URL.Query().Get("to"))
		if err1 != nil || err2 != nil || !to.After(from) || to.Sub(from) > 31*24*time.Hour {
			writeJSON(w, 400, map[string]string{"error": "invalid_date_range"})
			return
		}
		if _, err := h.Store.GetProvider(r.Context(), parts[3]); errors.Is(err, ErrNotFound) {
			writeJSON(w, 404, map[string]string{"error": "provider_not_found"})
			return
		} else if err != nil {
			writeJSON(w, 500, map[string]string{"error": "provider_load_failed"})
			return
		}
		rows, err := h.Store.ListSlots(r.Context(), parts[3], from, to)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "availability_load_failed"})
			return
		}
		writeJSON(w, 200, rows)
	case patient && parts[2] == "bookings" && len(parts) == 3 && r.Method == http.MethodGet:
		rows, err := h.Store.ListBookings(r.Context(), user.ID, false)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "bookings_load_failed"})
			return
		}
		writeJSON(w, 200, rows)
	case patient && parts[2] == "bookings" && len(parts) == 3 && r.Method == http.MethodPost:
		var in BookingInput
		if !decodeJSON(w, r, &in) {
			return
		}
		if err := validateBooking(in); err != nil {
			writeJSON(w, 400, map[string]string{"error": err.Error()})
			return
		}
		v, err := h.Store.CreateBooking(r.Context(), user.ID, in)
		if errors.Is(err, ErrSlotUnavailable) {
			writeJSON(w, 409, map[string]string{"error": "slot_unavailable"})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "booking_create_failed"})
			return
		}
		writeJSON(w, 201, v)
	case patient && parts[2] == "bookings" && len(parts) == 5 && parts[4] == "status" && r.Method == http.MethodPatch:
		var in struct {
			Status string `json:"status"`
		}
		if !decodeJSON(w, r, &in) {
			return
		}
		if in.Status != "cancelled" {
			writeJSON(w, 400, map[string]string{"error": "invalid_patient_booking_status"})
			return
		}
		v, err := h.Store.TransitionBooking(r.Context(), user.ID, "patient", parts[3], in.Status)
		h.transitionResult(w, v, err)
	case clinician && parts[2] == "profile" && len(parts) == 3 && r.Method == http.MethodGet:
		v, err := h.Store.GetProviderForUser(r.Context(), user.ID)
		if errors.Is(err, ErrNotFound) {
			writeJSON(w, 404, map[string]string{"error": "provider_profile_required"})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "provider_profile_load_failed"})
			return
		}
		writeJSON(w, 200, v)
	case clinician && parts[2] == "profile" && len(parts) == 3 && r.Method == http.MethodPut:
		var in ProfileInput
		if !decodeJSON(w, r, &in) {
			return
		}
		if err := validateProfile(in); err != nil {
			writeJSON(w, 400, map[string]string{"error": err.Error()})
			return
		}
		v, err := h.Store.UpsertProvider(r.Context(), user.ID, in)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "provider_profile_save_failed"})
			return
		}
		writeJSON(w, 200, v)
	case clinician && parts[2] == "availability" && len(parts) == 3 && r.Method == http.MethodGet:
		from, err1 := time.Parse(time.RFC3339, r.URL.Query().Get("from"))
		to, err2 := time.Parse(time.RFC3339, r.URL.Query().Get("to"))
		if err1 != nil || err2 != nil || !to.After(from) || to.Sub(from) > 93*24*time.Hour {
			writeJSON(w, 400, map[string]string{"error": "invalid_date_range"})
			return
		}
		rows, err := h.Store.ListClinicianSlots(r.Context(), user.ID, from, to)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "availability_load_failed"})
			return
		}
		writeJSON(w, 200, rows)
	case clinician && parts[2] == "availability" && len(parts) == 4 && r.Method == http.MethodPut:
		var in SlotInput
		if !decodeJSON(w, r, &in) {
			return
		}
		if err := validateSlot(in); err != nil {
			writeJSON(w, 400, map[string]string{"error": err.Error()})
			return
		}
		v, err := h.Store.UpdateSlot(r.Context(), user.ID, parts[3], in)
		if errors.Is(err, ErrNotFound) {
			writeJSON(w, 404, map[string]string{"error": "availability_not_found"})
			return
		}
		if errors.Is(err, ErrSlotUnavailable) {
			writeJSON(w, 409, map[string]string{"error": "availability_unavailable"})
			return
		}
		if errors.Is(err, ErrInvalidTransition) {
			writeJSON(w, 409, map[string]string{"error": "invalid_availability_transition"})
			return
		}
		if err != nil {
			if err.Error() == "invalid_slot_modes" {
				writeJSON(w, 400, map[string]string{"error": "invalid_slot_modes"})
				return
			}
			writeJSON(w, 500, map[string]string{"error": "availability_update_failed"})
			return
		}
		writeJSON(w, 200, v)
	case clinician && parts[2] == "availability" && len(parts) == 5 && parts[4] == "block" && r.Method == http.MethodPost:
		v, err := h.Store.BlockSlot(r.Context(), user.ID, parts[3])
		if errors.Is(err, ErrNotFound) {
			writeJSON(w, 404, map[string]string{"error": "availability_not_found"})
			return
		}
		if errors.Is(err, ErrSlotUnavailable) {
			writeJSON(w, 409, map[string]string{"error": "availability_unavailable"})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "availability_block_failed"})
			return
		}
		writeJSON(w, 200, v)
	case clinician && parts[2] == "availability" && len(parts) == 3 && r.Method == http.MethodPost:
		var in SlotInput
		if !decodeJSON(w, r, &in) {
			return
		}
		if err := validateSlot(in); err != nil {
			writeJSON(w, 400, map[string]string{"error": err.Error()})
			return
		}
		v, err := h.Store.CreateSlot(r.Context(), user.ID, in)
		if errors.Is(err, ErrNotFound) {
			writeJSON(w, 404, map[string]string{"error": "provider_profile_required"})
			return
		}
		if errors.Is(err, ErrSlotUnavailable) {
			writeJSON(w, 409, map[string]string{"error": "overlapping_slot"})
			return
		}
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "availability_create_failed"})
			return
		}
		writeJSON(w, 201, v)
	case clinician && parts[2] == "bookings" && len(parts) == 3 && r.Method == http.MethodGet:
		rows, err := h.Store.ListBookings(r.Context(), user.ID, true)
		if err != nil {
			writeJSON(w, 500, map[string]string{"error": "bookings_load_failed"})
			return
		}
		writeJSON(w, 200, rows)
	case clinician && parts[2] == "bookings" && len(parts) == 4 && r.Method == http.MethodPatch:
		var in struct {
			Status string `json:"status"`
		}
		if !decodeJSON(w, r, &in) {
			return
		}
		if in.Status != "confirmed" && in.Status != "rejected" && in.Status != "completed" && in.Status != "cancelled" && in.Status != "no_show" {
			writeJSON(w, 400, map[string]string{"error": "invalid_provider_booking_status"})
			return
		}
		v, err := h.Store.TransitionBooking(r.Context(), user.ID, clinicianActor(user), parts[3], in.Status)
		h.transitionResult(w, v, err)
	default:
		writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
	}
}
func clinicianActor(user identity.AuthenticatedUser) string {
	for _, role := range user.Roles {
		if role == "provider_admin" { return role }
	}
	return "clinician"
}

func (h Handler) transitionResult(w http.ResponseWriter, v Booking, err error) {
	if errors.Is(err, ErrNotFound) {
		writeJSON(w, 404, map[string]string{"error": "booking_not_found"})
		return
	}
	if errors.Is(err, ErrInvalidTransition) {
		writeJSON(w, 409, map[string]string{"error": "invalid_booking_transition"})
		return
	}
	if err != nil {
		writeJSON(w, 500, map[string]string{"error": "booking_update_failed"})
		return
	}
	writeJSON(w, 200, v)
}
func decodeJSON(w http.ResponseWriter, r *http.Request, v any) bool {
	d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024))
	d.DisallowUnknownFields()
	if err := d.Decode(v); err != nil {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return false
	}
	if d.Decode(&struct{}{}) != io.EOF {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return false
	}
	return true
}
func writeJSON(w http.ResponseWriter, status int, v any) {
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(v)
}
