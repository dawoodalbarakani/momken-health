package identity

import (
	"context"
	"errors"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

type fakeAuth struct {
	requestErr     error
	verifyResult   VerifyResult
	verifyErr      error
	requestedPhone string
}

func (f *fakeAuth) RequestOTP(_ context.Context, p string) error {
	f.requestedPhone = p
	return f.requestErr
}
func (f *fakeAuth) VerifyOTP(context.Context, string, string) (VerifyResult, error) {
	return f.verifyResult, f.verifyErr
}
func (f *fakeAuth) DemoAgentSession(context.Context) (VerifyResult, error) {
	return f.verifyResult, f.verifyErr
}
func TestRequestOTPReturnsAcceptedWithoutLeakingCode(t *testing.T) {
	f := &fakeAuth{}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != http.StatusAccepted {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if strings.Contains(w.Body.String(), "code") || strings.Contains(w.Body.String(), "967771234567") {
		t.Fatal("response leaked sensitive data")
	}
}
func TestRequestOTPRejectsInvalidPhone(t *testing.T) {
	f := &fakeAuth{requestErr: ErrInvalidPhone}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"0771234567"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != 400 {
		t.Fatalf("status=%d", w.Code)
	}
}
func TestRequestOTPFailsClosedWithoutSMSProvider(t *testing.T) {
	f := &fakeAuth{requestErr: ErrDeliveryUnavailable}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != 503 {
		t.Fatalf("status=%d", w.Code)
	}
}
func TestRequestOTPReturnsBadGatewayWhenWhatsAppDeliveryFails(t *testing.T) {
	f := &fakeAuth{requestErr: ErrDeliveryFailed}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != http.StatusBadGateway || !strings.Contains(w.Body.String(), `"error":"otp_delivery_failed"`) {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
}
func TestVerifyOTPReturnsBearerSession(t *testing.T) {
	exp := time.Date(2026, 1, 1, 0, 0, 0, 0, time.UTC)
	f := &fakeAuth{verifyResult: VerifyResult{AccessToken: "opaque-token", ExpiresAt: exp, UserID: "user-1"}}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/verify", strings.NewReader(`{"phone":"+967771234567","code":"123456"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != 200 || !strings.Contains(w.Body.String(), `"token_type":"Bearer"`) || !strings.Contains(w.Body.String(), "opaque-token") {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if w.Header().Get("Cache-Control") != "no-store" {
		t.Fatal("auth response must not be cached")
	}
}
func TestVerifyOTPMapsAttemptLimit(t *testing.T) {
	f := &fakeAuth{verifyErr: ErrTooManyAttempts}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/verify", strings.NewReader(`{"phone":"+967771234567","code":"123456"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != http.StatusTooManyRequests {
		t.Fatalf("status=%d", w.Code)
	}
}
func TestAuthHandlerRejectsUnknownJSONFields(t *testing.T) {
	f := &fakeAuth{}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567","admin":true}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != 400 {
		t.Fatalf("status=%d", w.Code)
	}
}


func TestAuthHandlerRejectsTrailingJSONValue(t *testing.T) {
	f := &fakeAuth{}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567"} {"phone":"+967771234568"}`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if f.requestedPhone != "" {
		t.Fatalf("service called with phone %q despite trailing JSON", f.requestedPhone)
	}
}

func TestAuthHandlerRejectsTrailingNonJSONData(t *testing.T) {
	f := &fakeAuth{}
	r := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(`{"phone":"+967771234567"} trailing`))
	w := httptest.NewRecorder()
	HTTPHandler{f}.ServeHTTP(w, r)
	if w.Code != http.StatusBadRequest {
		t.Fatalf("status=%d body=%s", w.Code, w.Body.String())
	}
	if f.requestedPhone != "" {
		t.Fatalf("service called with phone %q despite trailing data", f.requestedPhone)
	}
}

var _ = errors.New
