package appointments

import (
	"testing"
	"time"
)

func TestBookingTransitions(t *testing.T) {
	tests := []struct {
		from, to string
		ok       bool
	}{
		{"requested", "confirmed", true}, {"requested", "rejected", true}, {"requested", "cancelled", true},
		{"confirmed", "completed", true}, {"confirmed", "cancelled", true},
		{"rejected", "confirmed", false}, {"cancelled", "confirmed", false}, {"completed", "cancelled", false},
		{"requested", "completed", false}, {"confirmed", "requested", false},
	}
	for _, tt := range tests {
		t.Run(tt.from+"_to_"+tt.to, func(t *testing.T) {
			if got := CanTransition(tt.from, tt.to); got != tt.ok {
				t.Fatalf("CanTransition(%q,%q)=%v want %v", tt.from, tt.to, got, tt.ok)
			}
		})
	}
}

func TestVisitModeMustBeOfferedBySlot(t *testing.T) {
	if !SlotOffersMode("in-person,video", "video") {
		t.Fatal("video mode should be accepted")
	}
	if SlotOffersMode("in-person", "video") {
		t.Fatal("unoffered video mode accepted")
	}
	if SlotOffersMode("in-person,video", "remote") {
		t.Fatal("unknown mode accepted")
	}
	if !modesSubset("video", "in-person,video") {
		t.Fatal("subset mode should be accepted")
	}
	if modesSubset("phone", "in-person,video") {
		t.Fatal("slot cannot offer mode missing from provider profile")
	}
}

func TestProfileAndSlotValidation(t *testing.T) {
	profile := ProfileInput{DisplayName: "Dr. Example", Specialty: "Family medicine", FacilityName: "Example Clinic", Location: "Sanaa", VisitModes: "in-person,video"}
	if err := validateProfile(profile); err != nil {
		t.Fatalf("valid provider profile rejected: %v", err)
	}
	profile.VisitModes = "in-person,in-person"
	if err := validateProfile(profile); err == nil {
		t.Fatal("duplicate visit mode accepted")
	}
	future := time.Now().Add(time.Hour)
	slot := SlotInput{StartsAt: future, EndsAt: future.Add(30 * time.Minute), VisitModes: "in-person"}
	if err := validateSlot(slot); err != nil {
		t.Fatalf("valid availability slot rejected: %v", err)
	}
	slot.EndsAt = slot.StartsAt
	if err := validateSlot(slot); err == nil {
		t.Fatal("zero-duration slot accepted")
	}
}


func TestBookingTransitionsAreActorAware(t *testing.T) {
	tests := []struct {
		name, actor, from, to string
		allowed bool
	}{
		{"provider confirms request", "clinician", "requested", "confirmed", true},
		{"provider admin confirms request", "provider_admin", "requested", "confirmed", true},
		{"patient cannot confirm request", "patient", "requested", "confirmed", false},
		{"patient cannot reject request", "patient", "requested", "rejected", false},
		{"provider rejects request", "clinician", "requested", "rejected", true},
		{"patient cancels request", "patient", "requested", "cancelled", true},
		{"provider cancels request", "clinician", "requested", "cancelled", true},
		{"patient cancels confirmed booking", "patient", "confirmed", "cancelled", true},
		{"provider cancels confirmed booking", "clinician", "confirmed", "cancelled", true},
		{"provider completes confirmed booking", "clinician", "confirmed", "completed", true},
		{"patient cannot complete booking", "patient", "confirmed", "completed", false},
		{"provider records no show", "clinician", "confirmed", "no_show", true},
		{"patient cannot record no show", "patient", "confirmed", "no_show", false},
		{"provider cannot reopen rejected booking", "clinician", "rejected", "confirmed", false},
		{"patient cannot reopen cancelled booking", "patient", "cancelled", "confirmed", false},
		{"provider cannot reopen completed booking", "clinician", "completed", "confirmed", false},
		{"provider cannot reopen no show booking", "clinician", "no_show", "confirmed", false},
		{"unknown actor is denied", "platform_admin", "requested", "cancelled", false},
		{"unknown state is denied", "clinician", "unknown", "confirmed", false},
	}
	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			if got := CanTransitionForActor(tt.actor, tt.from, tt.to); got != tt.allowed {
				t.Fatalf("CanTransitionForActor(%q,%q,%q)=%v want %v", tt.actor, tt.from, tt.to, got, tt.allowed)
			}
		})
	}
}
