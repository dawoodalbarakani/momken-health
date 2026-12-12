package config

import "testing"

func TestLoadUsesDefaultPortAndRequiresDatabaseURL(t *testing.T) {
	t.Setenv("PORT", "")
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("DEV_OTP_CODE", "")
	cfg, err := Load()
	if err != nil {
		t.Fatalf("Load() error = %v", err)
	}
	if cfg.Port != "8080" {
		t.Fatalf("Port = %q, want 8080", cfg.Port)
	}
	if cfg.DatabaseURL == "" {
		t.Fatal("DatabaseURL must be populated")
	}
}
func TestLoadRejectsMissingDatabaseURL(t *testing.T) {
	t.Setenv("DATABASE_URL", "")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("DEV_OTP_CODE", "")
	if _, err := Load(); err == nil {
		t.Fatal("Load() accepted missing DATABASE_URL")
	}
}
func TestLoadRejectsWeakOTPSecret(t *testing.T) {
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "short")
	t.Setenv("DEV_OTP_CODE", "")
	if _, err := Load(); err == nil {
		t.Fatal("Load() accepted weak OTP secret")
	}
}
func TestLoadRejectsDevelopmentOTPOutsideDevelopment(t *testing.T) {
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("APP_ENV", "production")
	t.Setenv("DEV_OTP_CODE", "246810")
	if _, err := Load(); err == nil {
		t.Fatal("development OTP accepted outside development")
	}
}
func TestLoadRejectsInvalidDevelopmentOTP(t *testing.T) {
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("APP_ENV", "development")
	t.Setenv("DEV_OTP_CODE", "12345")
	if _, err := Load(); err == nil {
		t.Fatal("invalid development OTP accepted")
	}
}
func TestLoadAcceptsDevelopmentOTPOnlyInDevelopment(t *testing.T) {
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("APP_ENV", "development")
	t.Setenv("DEV_OTP_CODE", "246810")
	cfg, err := Load()
	if err != nil {
		t.Fatal(err)
	}
	if cfg.DevOTPCode != "246810" {
		t.Fatalf("DevOTPCode=%q", cfg.DevOTPCode)
	}
}
func TestLoadReadsMomkenWhatsAppAPIKey(t *testing.T) {
	t.Setenv("DATABASE_URL", "postgres://momken:secret@localhost:5432/momken_health?sslmode=disable")
	t.Setenv("OTP_HMAC_SECRET", "0123456789abcdef0123456789abcdef")
	t.Setenv("DEV_OTP_CODE", "")
	t.Setenv("wa_momken_api_key", "configured-key")
	cfg, err := Load()
	if err != nil {
		t.Fatal(err)
	}
	if cfg.WhatsAppAPIKey != "configured-key" {
		t.Fatal("WhatsApp API key was not loaded")
	}
}
