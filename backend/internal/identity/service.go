package identity

import (
	"context"
	"errors"
	"fmt"
	"time"
)

var ErrDeliveryUnavailable = errors.New("SMS delivery is not configured")
var ErrDeliveryFailed = errors.New("OTP delivery failed")
var ErrDemoAgentUnavailable = errors.New("demo agent is available only in development")

type ChallengeStore interface {
	CreateChallenge(context.Context, string, string, time.Time, time.Time) error
	ConsumeChallenge(context.Context, string, string, time.Time) (bool, error)
	FindOrCreateUser(context.Context, string, time.Time) (string, error)
	CreateSession(context.Context, string, string, time.Time, time.Time) error
	AddRole(context.Context, string, string) error
}
type SMSDelivery interface {
	SendOTP(context.Context, string, string) error
}
type Service struct {
	Store      ChallengeStore
	SMS        SMSDelivery
	HMACSecret string
	DevOTPCode string
	Now        func() time.Time
}
type VerifyResult struct {
	AccessToken string
	ExpiresAt   time.Time
	UserID      string
}

func (s Service) now() time.Time {
	if s.Now != nil {
		return s.Now().UTC()
	}
	return time.Now().UTC()
}
func (s Service) RequestOTP(c context.Context, p string) error {
	p, e := NormalizePhone(p)
	if e != nil {
		return e
	}

	// A configured delivery provider always takes precedence over the fixed
	// development code. The fixed code remains a local-only fallback when
	// no provider is configured; it must never silently suppress WhatsApp.
	code := ""
	if s.SMS == nil {
		code = s.DevOTPCode
		if code == "" {
			return ErrDeliveryUnavailable
		}
	} else {
		code, e = GenerateOTP()
		if e != nil {
			return e
		}
	}

	now := s.now()
	if e = s.Store.CreateChallenge(c, p, HashOTP(s.HMACSecret, p, code), now.Add(5*time.Minute), now); e != nil {
		return e
	}
	if s.SMS != nil {
		if e = s.SMS.SendOTP(c, p, code); e != nil {
			return fmt.Errorf("%w: %v", ErrDeliveryFailed, e)
		}
	}
	return nil
}
func (s Service) VerifyOTP(c context.Context, p, code string) (VerifyResult, error) {
	p, e := NormalizePhone(p)
	if e != nil {
		return VerifyResult{}, e
	}
	if len(code) != 6 {
		return VerifyResult{}, ErrInvalidOTP
	}
	now := s.now()
	ok, e := s.Store.ConsumeChallenge(c, p, HashOTP(s.HMACSecret, p, code), now)
	if e != nil {
		return VerifyResult{}, e
	}
	if !ok {
		return VerifyResult{}, ErrInvalidOTP
	}
	u, e := s.Store.FindOrCreateUser(c, p, now)
	if e != nil {
		return VerifyResult{}, e
	}
	token, hash, e := GenerateSessionToken()
	if e != nil {
		return VerifyResult{}, e
	}
	exp := now.Add(30 * 24 * time.Hour)
	if e = s.Store.CreateSession(c, u, hash, exp, now); e != nil {
		return VerifyResult{}, e
	}
	return VerifyResult{token, exp, u}, nil
}

// DemoAgentSession creates a short-lived, read-only demo identity. It is disabled unless a development OTP is configured.
func (s Service) DemoAgentSession(c context.Context) (VerifyResult, error) {
	if s.DevOTPCode == "" {
		return VerifyResult{}, ErrDemoAgentUnavailable
	}
	now := s.now()
	userID, err := s.Store.FindOrCreateUser(c, "+967700000001", now)
	if err != nil {
		return VerifyResult{}, err
	}
	if err = s.Store.AddRole(c, userID, "demo_agent"); err != nil {
		return VerifyResult{}, err
	}
	token, hash, err := GenerateSessionToken()
	if err != nil {
		return VerifyResult{}, err
	}
	expires := now.Add(8 * time.Hour)
	if err = s.Store.CreateSession(c, userID, hash, expires, now); err != nil {
		return VerifyResult{}, err
	}
	return VerifyResult{AccessToken: token, ExpiresAt: expires, UserID: userID}, nil
}
