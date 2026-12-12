package config

import (
	"errors"
	"os"
	"regexp"
	"strings"
)

type Config struct {
	Port           string
	DatabaseURL    string
	OTPHMACSecret  string
	DevOTPCode     string
	WhatsAppAPIKey string
}

var devOTPPattern = regexp.MustCompile(`^[0-9]{6}$`)

func Load() (Config, error) {
	port := strings.TrimSpace(os.Getenv("PORT"))
	if port == "" {
		port = "8080"
	}
	databaseURL := strings.TrimSpace(os.Getenv("DATABASE_URL"))
	if databaseURL == "" {
		return Config{}, errors.New("DATABASE_URL is required")
	}
	secret := strings.TrimSpace(os.Getenv("OTP_HMAC_SECRET"))
	if len(secret) < 32 {
		return Config{}, errors.New("OTP_HMAC_SECRET must be at least 32 characters")
	}
	devCode := strings.TrimSpace(os.Getenv("DEV_OTP_CODE"))
	if devCode != "" {
		if strings.TrimSpace(os.Getenv("APP_ENV")) != "development" {
			return Config{}, errors.New("DEV_OTP_CODE is allowed only when APP_ENV=development")
		}
		if !devOTPPattern.MatchString(devCode) {
			return Config{}, errors.New("DEV_OTP_CODE must be exactly six digits")
		}
	}
	apiKey := strings.TrimSpace(os.Getenv("wa_momken_api_key"))
	return Config{Port: port, DatabaseURL: databaseURL, OTPHMACSecret: secret, DevOTPCode: devCode, WhatsAppAPIKey: apiKey}, nil
}
