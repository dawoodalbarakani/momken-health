package identity

import (
	"context"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
)

func TestMomkenWhatsAppDeliverySendsBearerAndOTPMessage(t *testing.T) {
	var authorization string
	var payload map[string]string
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		authorization = r.Header.Get("Authorization")
		if r.Method != http.MethodPost || r.URL.Path != "/v1/messages" {
			t.Errorf("unexpected request %s %s", r.Method, r.URL.Path)
		}
		if err := json.NewDecoder(r.Body).Decode(&payload); err != nil {
			t.Errorf("decode request: %v", err)
		}
		w.WriteHeader(http.StatusAccepted)
	}))
	defer server.Close()
	delivery := MomkenWhatsAppDelivery{APIKey: "unit-test-key", Endpoint: server.URL + "/v1/messages", Client: server.Client()}
	if err := delivery.SendOTP(context.Background(), "+967771234567", "123456"); err != nil {
		t.Fatal(err)
	}
	if authorization != "Bearer unit-test-key" {
		t.Fatal("authorization header not set correctly")
	}
	if payload["to"] != "967771234567" {
		t.Fatalf("recipient = %q", payload["to"])
	}
	if !strings.Contains(payload["message"], "123456") || !strings.Contains(payload["message"], "5") {
		t.Fatal("OTP or expiry missing from message")
	}
}

func TestMomkenWhatsAppDeliveryHidesProviderResponseOnFailure(t *testing.T) {
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		http.Error(w, "private-provider-detail", http.StatusUnauthorized)
	}))
	defer server.Close()
	delivery := MomkenWhatsAppDelivery{APIKey: "unit-test-key", Endpoint: server.URL, Client: server.Client()}
	err := delivery.SendOTP(context.Background(), "+967771234567", "123456")
	if err == nil {
		t.Fatal("expected provider failure")
	}
	if strings.Contains(err.Error(), "private-provider-detail") || strings.Contains(err.Error(), "unit-test-key") || strings.Contains(err.Error(), "123456") {
		t.Fatalf("provider error leaked sensitive data: %v", err)
	}
	if !strings.Contains(err.Error(), "401") {
		t.Fatalf("provider HTTP status should be retained for safe diagnostics: %v", err)
	}
}

func TestMomkenWhatsAppDeliveryRequiresAPIKey(t *testing.T) {
	delivery := MomkenWhatsAppDelivery{}
	if err := delivery.SendOTP(context.Background(), "+967771234567", "123456"); err != ErrDeliveryUnavailable {
		t.Fatalf("error = %v, want delivery unavailable", err)
	}
}

func TestMomkenWhatsAppDeliveryDoesNotFollowRedirects(t *testing.T) {
	targetCalled := false
	target := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		targetCalled = true
		w.WriteHeader(http.StatusOK)
	}))
	defer target.Close()
	redirect := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		http.Redirect(w, r, target.URL, http.StatusFound)
	}))
	defer redirect.Close()
	delivery := MomkenWhatsAppDelivery{APIKey: "unit-test-key", Endpoint: redirect.URL, Client: redirect.Client()}
	if err := delivery.SendOTP(context.Background(), "+967771234567", "123456"); err == nil {
		t.Fatal("redirect response must not be treated as a successful OTP delivery")
	}
	if targetCalled {
		t.Fatal("provider client followed a redirect with an authenticated request")
	}
}
