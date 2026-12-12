package identity

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"net/http"
	"strings"
	"time"
)

const momkenWhatsAppMessagesEndpoint = "https://wa.momken.com/v1/messages"

type MomkenWhatsAppDelivery struct {
	APIKey   string
	Endpoint string
	Client   *http.Client
}

func (d MomkenWhatsAppDelivery) SendOTP(ctx context.Context, phone, code string) error {
	apiKey := strings.TrimSpace(d.APIKey)
	if apiKey == "" {
		return ErrDeliveryUnavailable
	}
	endpoint := strings.TrimSpace(d.Endpoint)
	if endpoint == "" {
		endpoint = momkenWhatsAppMessagesEndpoint
	}
	client := d.Client
	if client == nil {
		client = &http.Client{Timeout: 8 * time.Second}
	}
	recipient := strings.TrimPrefix(phone, "+")
	payload := struct {
		To      string `json:"to"`
		Message string `json:"message"`
	}{
		To:      recipient,
		Message: "رمز التحقق الخاص بك: " + code + ". صالح لمدة 5 دقائق.",
	}
	body, err := json.Marshal(payload)
	if err != nil {
		return errors.New("WhatsApp OTP request could not be prepared")
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, endpoint, bytes.NewReader(body))
	if err != nil {
		return errors.New("WhatsApp OTP request could not be prepared")
	}
	req.Header.Set("Authorization", "Bearer "+apiKey)
	req.Header.Set("Content-Type", "application/json")
	safeClient := *client
	safeClient.CheckRedirect = func(_ *http.Request, _ []*http.Request) error {
		return http.ErrUseLastResponse
	}
	resp, err := safeClient.Do(req)
	if err != nil {
		return errors.New("WhatsApp OTP delivery failed")
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return fmt.Errorf("WhatsApp OTP provider rejected the request (HTTP %d)", resp.StatusCode)
	}
	return nil
}
