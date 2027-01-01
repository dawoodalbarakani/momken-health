package appointments

import (
	"context"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"net/url"
	"os"
	"strings"
	"testing"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/database"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
)

func TestAppointmentScheduleAndBookingLifecyclePostgres(t *testing.T) {
	if os.Getenv("APP_ENV") != "development" || os.Getenv("DATABASE_URL") == "" {
		t.Skip("requires the Momken Health development database")
	}
	ctx := context.Background()
	db, err := database.Open(ctx, os.Getenv("DATABASE_URL"))
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	if err := database.ApplyMigrations(ctx, db); err != nil {
		t.Fatalf("apply database migrations: %v", err)
	}
	stamp := time.Now().UnixNano() % 1_000_000_000_000
	clinicianPhone := fmt.Sprintf("+999%012d", stamp)
	patientPhone := fmt.Sprintf("+998%012d", stamp)
	var clinicianID, patientID string
	if err := db.QueryRowContext(ctx, `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, clinicianPhone).Scan(&clinicianID); err != nil {
		t.Fatal(err)
	}
	if err := db.QueryRowContext(ctx, `INSERT INTO momken.users(phone_e164) VALUES($1) RETURNING id::text`, patientPhone).Scan(&patientID); err != nil {
		t.Fatal(err)
	}
	defer func() {
		_, _ = db.ExecContext(ctx, `DELETE FROM momken.appointment_bookings WHERE patient_id IN ($1::uuid,$2::uuid) OR provider_id IN (SELECT id FROM momken.provider_profiles WHERE user_id IN ($1::uuid,$2::uuid))`, clinicianID, patientID)
		_, _ = db.ExecContext(ctx, `DELETE FROM momken.audit_events WHERE actor_id IN ($1::uuid,$2::uuid) AND resource_type='appointment_booking'`, clinicianID, patientID)
		_, _ = db.ExecContext(ctx, `DELETE FROM momken.users WHERE id IN ($1::uuid,$2::uuid)`, clinicianID, patientID)
	}()
	authStore := identity.Store{DB: db}
	if err := authStore.AddRole(ctx, clinicianID, "clinician"); err != nil {
		t.Fatal(err)
	}
	if err := authStore.AddRole(ctx, patientID, "patient"); err != nil {
		t.Fatal(err)
	}
	clinicianToken, clinicianHash, err := identity.GenerateSessionToken()
	if err != nil {
		t.Fatal(err)
	}
	patientToken, patientHash, err := identity.GenerateSessionToken()
	if err != nil {
		t.Fatal(err)
	}
	expires := time.Now().UTC().Add(time.Hour)
	if err := authStore.CreateSession(ctx, clinicianID, clinicianHash, expires, time.Now().UTC()); err != nil {
		t.Fatal(err)
	}
	if err := authStore.CreateSession(ctx, patientID, patientHash, expires, time.Now().UTC()); err != nil {
		t.Fatal(err)
	}
	clinicianIdentity, err := authStore.Authenticate(ctx, clinicianToken, time.Now().UTC())
	if err != nil {
		t.Fatal(err)
	}
	patientIdentity, err := authStore.Authenticate(ctx, patientToken, time.Now().UTC())
	if err != nil {
		t.Fatal(err)
	}
	if clinicianIdentity.ID != clinicianID || !identityRolePresent(clinicianIdentity.Roles, "clinician") {
		t.Fatalf("clinician session identity mismatch: id=%s roles=%v", clinicianIdentity.ID, clinicianIdentity.Roles)
	}
	if patientIdentity.ID != patientID || identityRolePresent(patientIdentity.Roles, "clinician") {
		t.Fatalf("patient session identity mismatch: id=%s roles=%v", patientIdentity.ID, patientIdentity.Roles)
	}
	store := SQLStore{DB: db}
	base := Handler{Store: store}
	clinicianAPI := identity.RequireSession(authStore, identity.RequireRoles("clinician", "provider_admin")(base))
	patientAPI := identity.RequireSession(authStore, identity.RequireRoles("patient")(base))
	call := func(h http.Handler, method, path, body, token string) *httptest.ResponseRecorder {
		r := httptest.NewRequest(method, path, strings.NewReader(body))
		r.Header.Set("Authorization", "Bearer "+token)
		w := httptest.NewRecorder()
		h.ServeHTTP(w, r)
		return w
	}
	profile := `{"display_name":"Temporary QA Clinician","specialty":"Family medicine","facility_name":"Temporary QA Clinic","location":"DEV QA","bio":"ephemeral integration fixture","visit_modes":"in-person,video"}`
	if w := call(clinicianAPI, http.MethodPut, "/v1/clinician/profile", profile, clinicianToken); w.Code != http.StatusOK {
		t.Fatalf("save clinician profile: %d %s", w.Code, w.Body.String())
	}
	if w := call(clinicianAPI, http.MethodGet, "/v1/clinician/availability?from=2026-12-01T00:00:00Z&to=2027-01-01T00:00:00Z", "", patientToken); w.Code != http.StatusForbidden {
		t.Fatalf("patient must not access clinician schedule: %d", w.Code)
	}
	if w := call(patientAPI, http.MethodGet, "/v1/patient/providers", "", clinicianToken); w.Code != http.StatusForbidden {
		t.Fatalf("clinician must not access patient API: %d", w.Code)
	}

	start := time.Now().UTC().Add(2 * time.Hour).Truncate(time.Minute)
	editStart := start.Add(2 * time.Hour)
	create := func(at time.Time) Slot {
		body, _ := json.Marshal(SlotInput{StartsAt: at, EndsAt: at.Add(30 * time.Minute), VisitModes: "in-person"})
		w := call(clinicianAPI, http.MethodPost, "/v1/clinician/availability", string(body), clinicianToken)
		if w.Code != http.StatusCreated {
			t.Fatalf("create slot: %d %s", w.Code, w.Body.String())
		}
		var slot Slot
		if err := json.Unmarshal(w.Body.Bytes(), &slot); err != nil {
			t.Fatal(err)
		}
		return slot
	}
	bookable := create(start)
	editable := create(editStart)
	from := time.Now().UTC().Add(-time.Hour)
	to := time.Now().UTC().Add(24 * time.Hour)
	q := url.Values{"from": {from.Format(time.RFC3339)}, "to": {to.Format(time.RFC3339)}}
	w := call(clinicianAPI, http.MethodGet, "/v1/clinician/availability?"+q.Encode(), "", clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), bookable.ID) {
		t.Fatalf("clinician schedule list: %d %s", w.Code, w.Body.String())
	}
	overlapInput, _ := json.Marshal(SlotInput{StartsAt: start.Add(15 * time.Minute), EndsAt: start.Add(45 * time.Minute), VisitModes: "in-person"})
	w = call(clinicianAPI, http.MethodPut, "/v1/clinician/availability/"+editable.ID, string(overlapInput), clinicianToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("overlapping schedule edit must conflict, got %d %s", w.Code, w.Body.String())
	}
	updatedInput := SlotInput{StartsAt: editStart.Add(30 * time.Minute), EndsAt: editStart.Add(time.Hour), VisitModes: "in-person"}
	updatedBody, _ := json.Marshal(updatedInput)
	w = call(clinicianAPI, http.MethodPut, "/v1/clinician/availability/"+editable.ID, string(updatedBody), clinicianToken)
	var updatedSlot Slot
	if w.Code != http.StatusOK || json.Unmarshal(w.Body.Bytes(), &updatedSlot) != nil || !updatedSlot.StartsAt.Equal(updatedInput.StartsAt) {
		t.Fatalf("update availability: %d %s", w.Code, w.Body.String())
	}
	w = call(clinicianAPI, http.MethodPost, "/v1/clinician/availability/"+editable.ID+"/block", "{}", clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"status":"blocked"`) {
		t.Fatalf("block availability: %d %s", w.Code, w.Body.String())
	}

	providers := call(patientAPI, http.MethodGet, "/v1/patient/providers", "", patientToken)
	if providers.Code != http.StatusOK {
		t.Fatalf("provider directory: %d %s", providers.Code, providers.Body.String())
	}
	var listed []Provider
	if err := json.Unmarshal(providers.Body.Bytes(), &listed); err != nil {
		t.Fatal(err)
	}
	ownedProvider, err := store.GetProviderForUser(ctx, clinicianID)
	if err != nil {
		t.Fatal(err)
	}
	foundOwnProvider := false
	for _, provider := range listed {
		if provider.ID == ownedProvider.ID {
			foundOwnProvider = true
		}
	}
	if !foundOwnProvider {
		t.Fatal("the authenticated clinician's published profile is missing from the directory")
	}
	w = call(patientAPI, http.MethodGet, "/v1/patient/providers/"+ownedProvider.ID+"/slots?"+q.Encode(), "", patientToken)
	if w.Code != http.StatusOK || strings.Contains(w.Body.String(), editable.ID) {
		t.Fatalf("patient must only see available slots: %d %s", w.Code, w.Body.String())
	}
	bookingBody := fmt.Sprintf(`{"slot_id":%q,"visit_type":"consultation","visit_mode":"in-person","notes":"temporary QA lifecycle"}`, bookable.ID)
	w = call(patientAPI, http.MethodPost, "/v1/patient/bookings", bookingBody, patientToken)
	if w.Code != http.StatusCreated || !strings.Contains(w.Body.String(), `"status":"requested"`) {
		t.Fatalf("request booking: %d %s", w.Code, w.Body.String())
	}
	var booking Booking
	if err := json.Unmarshal(w.Body.Bytes(), &booking); err != nil {
		t.Fatal(err)
	}
	if booking.ProviderID == "" || booking.ProviderName == "" || booking.Specialty == "" || booking.FacilityName == "" || booking.Location == "" || booking.StartsAt.IsZero() || booking.EndsAt.IsZero() || booking.CreatedAt.IsZero() {
		t.Fatalf("create booking response must satisfy the complete Booking contract: %+v", booking)
	}
	w = call(patientAPI, http.MethodPost, "/v1/patient/bookings", bookingBody, patientToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("double booking must conflict, got %d %s", w.Code, w.Body.String())
	}
	w = call(clinicianAPI, http.MethodPost, "/v1/clinician/availability/"+bookable.ID+"/block", "{}", clinicianToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("booked slot must not be blocked, got %d %s", w.Code, w.Body.String())
	}
	bookedEdit, _ := json.Marshal(SlotInput{StartsAt: start.Add(time.Hour), EndsAt: start.Add(90 * time.Minute), VisitModes: "in-person"})
	w = call(clinicianAPI, http.MethodPut, "/v1/clinician/availability/"+bookable.ID, string(bookedEdit), clinicianToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("booked slot must not be edited, got %d %s", w.Code, w.Body.String())
	}
	w = call(clinicianAPI, http.MethodGet, "/v1/clinician/bookings", "", clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), booking.ID) {
		t.Fatalf("clinician booking inbox: %d %s", w.Code, w.Body.String())
	}
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+booking.ID, `{"status":"confirmed"}`, clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"status":"confirmed"`) {
		t.Fatalf("confirm booking: %d %s", w.Code, w.Body.String())
	}
	var transitioned Booking
	if err := json.Unmarshal(w.Body.Bytes(), &transitioned); err != nil { t.Fatal(err) }
	if transitioned.ProviderID == "" || transitioned.ProviderName == "" || transitioned.Specialty == "" || transitioned.FacilityName == "" || transitioned.Location == "" || transitioned.StartsAt.IsZero() || transitioned.EndsAt.IsZero() || transitioned.CreatedAt.IsZero() {
		t.Fatalf("transition response must satisfy the complete Booking contract: %+v", transitioned)
	}
	w = call(patientAPI, http.MethodGet, "/v1/patient/bookings", "", patientToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"status":"confirmed"`) {
		t.Fatalf("patient booking history: %d %s", w.Code, w.Body.String())
	}
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+booking.ID, `{"status":"completed"}`, clinicianToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("booking cannot be completed before its scheduled end: %d %s", w.Code, w.Body.String())
	}
	if _, err := db.ExecContext(ctx, `UPDATE momken.provider_slots SET starts_at=now()-interval '1 hour',ends_at=now()-interval '30 minutes' WHERE id=$1::uuid`, bookable.ID); err != nil {
		t.Fatal(err)
	}
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+booking.ID, `{"status":"completed"}`, clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"status":"completed"`) {
		t.Fatalf("complete ended booking: %d %s", w.Code, w.Body.String())
	}
	var auditCount int
	if err := db.QueryRowContext(ctx, `SELECT count(*) FROM momken.audit_events WHERE actor_id=$1::uuid AND resource_type='appointment_booking' AND resource_id=$2`, clinicianID, booking.ID).Scan(&auditCount); err != nil { t.Fatal(err) }
	if auditCount != 2 { t.Fatalf("expected atomic audit entries for confirmation and completion, got %d", auditCount) }
	w = call(patientAPI, http.MethodPost, "/v1/patient/bookings", fmt.Sprintf(`{"slot_id":%q,"visit_type":"consultation","visit_mode":"in-person"}`, editable.ID), patientToken)
	if w.Code != http.StatusConflict {
		t.Fatalf("blocked slot must not be bookable, got %d %s", w.Code, w.Body.String())
	}

	noShowSlot := create(time.Now().UTC().Add(3 * time.Hour))
	noShowBody := fmt.Sprintf(`{"slot_id":%q,"visit_type":"consultation","visit_mode":"in-person"}`, noShowSlot.ID)
	w = call(patientAPI, http.MethodPost, "/v1/patient/bookings", noShowBody, patientToken)
	if w.Code != http.StatusCreated {
		t.Fatalf("request no-show fixture booking: %d %s", w.Code, w.Body.String())
	}
	var noShowBooking Booking
	if err := json.Unmarshal(w.Body.Bytes(), &noShowBooking); err != nil { t.Fatal(err) }
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+noShowBooking.ID, `{"status":"confirmed"}`, clinicianToken)
	if w.Code != http.StatusOK { t.Fatalf("confirm no-show fixture booking: %d %s", w.Code, w.Body.String()) }
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+noShowBooking.ID, `{"status":"no_show"}`, clinicianToken)
	if w.Code != http.StatusConflict { t.Fatalf("cannot mark no-show before slot end: %d %s", w.Code, w.Body.String()) }
	if _, err := db.ExecContext(ctx, `UPDATE momken.provider_slots SET starts_at=now()-interval '1 hour',ends_at=now()-interval '30 minutes' WHERE id=$1::uuid`, noShowSlot.ID); err != nil { t.Fatal(err) }
	w = call(clinicianAPI, http.MethodPatch, "/v1/clinician/bookings/"+noShowBooking.ID, `{"status":"no_show"}`, clinicianToken)
	if w.Code != http.StatusOK || !strings.Contains(w.Body.String(), `"status":"no_show"`) { t.Fatalf("record no-show: %d %s", w.Code, w.Body.String()) }
	var slotStatus string
	if err := db.QueryRowContext(ctx, `SELECT status FROM momken.provider_slots WHERE id=$1::uuid`, noShowSlot.ID).Scan(&slotStatus); err != nil { t.Fatal(err) }
	if slotStatus != "booked" { t.Fatalf("no-show must retain historical booked slot, got %q", slotStatus) }
	w = call(patientAPI, http.MethodPatch, "/v1/patient/bookings/"+noShowBooking.ID+"/status", `{"status":"cancelled"}`, patientToken)
	if w.Code != http.StatusConflict { t.Fatalf("terminal no-show booking cannot be reopened or cancelled: %d %s", w.Code, w.Body.String()) }
}

func identityRolePresent(roles []string, role string) bool {
	for _, value := range roles {
		if value == role {
			return true
		}
	}
	return false
}
