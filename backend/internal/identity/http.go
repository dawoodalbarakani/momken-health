package identity

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log/slog"
	"net/http"
	"strings"
	"time"
)

type AuthService interface {
	DemoAgentSession(context.Context) (VerifyResult, error)
	RequestOTP(context.Context, string) error
	VerifyOTP(context.Context, string, string) (VerifyResult, error)
}
type HTTPHandler struct{ Service AuthService }
type authRequest struct {
	Phone string `json:"phone"`
	Code  string `json:"code,omitempty"`
}

func (h HTTPHandler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
		return
	}
	var in authRequest
	d := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096))
	d.DisallowUnknownFields()
	if e := d.Decode(&in); e != nil {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return
	}
	if e := d.Decode(&struct{}{}); e != io.EOF {
		writeJSON(w, 400, map[string]string{"error": "invalid_request"})
		return
	}
	switch r.URL.Path {
	case "/v1/auth/demo-agent":
		v, e := h.Service.DemoAgentSession(r.Context())
		if errors.Is(e, ErrDemoAgentUnavailable) {
			writeJSON(w, http.StatusNotFound, map[string]string{"error": "not_found"})
			return
		}
		if e != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "demo_login_failed"})
			return
		}
		writeJSON(w, http.StatusOK, map[string]any{"access_token": v.AccessToken, "token_type": "Bearer", "expires_at": v.ExpiresAt.Format(time.RFC3339), "user_id": v.UserID})
	case "/v1/auth/otp/request":
		e := h.Service.RequestOTP(r.Context(), in.Phone)
		if errors.Is(e, ErrInvalidPhone) {
			writeJSON(w, 400, map[string]string{"error": "invalid_phone"})
			return
		}
		if errors.Is(e, ErrDeliveryUnavailable) {
			writeJSON(w, 503, map[string]string{"error": "otp_delivery_unavailable"})
			return
		}
		if errors.Is(e, ErrTooManyRequests) {
			writeJSON(w, 429, map[string]string{"error": "too_many_requests"})
			return
		}
		if errors.Is(e, ErrDeliveryFailed) {
			slog.Warn("OTP delivery failed", "error", e)
			writeJSON(w, http.StatusBadGateway, map[string]string{"error": "otp_delivery_failed"})
			return
		}
		if e != nil {
			writeJSON(w, 500, map[string]string{"error": "request_failed"})
			return
		}
		writeJSON(w, 202, map[string]string{"status": "accepted"})
	case "/v1/auth/otp/verify":
		v, e := h.Service.VerifyOTP(r.Context(), in.Phone, strings.TrimSpace(in.Code))
		if e != nil {
			status, code := 401, "invalid_or_expired_code"
			if errors.Is(e, ErrInvalidPhone) {
				status, code = 400, "invalid_phone"
			}
			if errors.Is(e, ErrTooManyAttempts) {
				status, code = 429, "too_many_attempts"
			}
			writeJSON(w, status, map[string]string{"error": code})
			return
		}
		writeJSON(w, 200, map[string]any{"access_token": v.AccessToken, "token_type": "Bearer", "expires_at": v.ExpiresAt.Format(time.RFC3339), "user_id": v.UserID})
	default:
		writeJSON(w, 404, map[string]string{"error": "not_found"})
	}
}
func writeJSON(w http.ResponseWriter, s int, v any) {
	w.WriteHeader(s)
	_ = json.NewEncoder(w).Encode(v)
}
