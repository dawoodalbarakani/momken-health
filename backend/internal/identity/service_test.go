package identity

import (
	"context"
	"testing"
	"time"
)

type memoryChallenges struct {
	hash     string
	expires  time.Time
	consumed bool
	phone    string
}

func (m *memoryChallenges) CreateChallenge(_ context.Context, p, h string, exp, now time.Time) error {
	m.phone = p
	m.hash = h
	m.expires = exp
	return nil
}
func (m *memoryChallenges) ConsumeChallenge(_ context.Context, p, h string, now time.Time) (bool, error) {
	if m.consumed || p != m.phone || !now.Before(m.expires) || h != m.hash {
		return false, nil
	}
	m.consumed = true
	return true, nil
}
func (m *memoryChallenges) FindOrCreateUser(context.Context, string, time.Time) (string, error) {
	return "user-1", nil
}
func (m *memoryChallenges) CreateSession(context.Context, string, string, time.Time, time.Time) error {
	return nil
}
func TestDevelopmentOTPUsesConfiguredFixedCode(t *testing.T) {
	now := time.Date(2026, 11, 30, 0, 0, 0, 0, time.UTC)
	store := &memoryChallenges{}
	svc := Service{Store: store, HMACSecret: "test-secret", DevOTPCode: "246810", Now: func() time.Time { return now }}
	if err := svc.RequestOTP(context.Background(), "+967771234567"); err != nil {
		t.Fatal(err)
	}
	if store.hash != HashOTP("test-secret", "+967771234567", "246810") {
		t.Fatal("fixed development code was not hashed into challenge")
	}
	if _, err := svc.VerifyOTP(context.Background(), "+967771234567", "246810"); err != nil {
		t.Fatalf("fixed code rejected: %v", err)
	}
	if _, err := svc.VerifyOTP(context.Background(), "+967771234567", "246810"); err == nil {
		t.Fatal("development OTP must be one-time")
	}
}
func TestDevelopmentOTPDoesNotRequireSMSProvider(t *testing.T) {
	svc := Service{Store: &memoryChallenges{}, HMACSecret: "test-secret", DevOTPCode: "246810"}
	if err := svc.RequestOTP(context.Background(), "+967771234567"); err != nil {
		t.Fatalf("dev request unexpectedly requires SMS: %v", err)
	}
}
func TestWithoutDevOTPStillRequiresSMSProvider(t *testing.T) {
	svc := Service{Store: &memoryChallenges{}, HMACSecret: "test-secret"}
	if err := svc.RequestOTP(context.Background(), "+967771234567"); err != ErrDeliveryUnavailable {
		t.Fatalf("error=%v, want delivery unavailable", err)
	}
}