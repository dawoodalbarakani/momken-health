package identity

import (
	"context"
	"database/sql"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"os"
	"strings"
	"testing"
	"time"

	_ "github.com/jackc/pgx/v5/stdlib"
)

func TestDevelopmentOTPHTTPFlowWithPostgres(t *testing.T) {
	url := os.Getenv("DATABASE_URL")
	if url == "" {
		t.Skip("DATABASE_URL is required for PostgreSQL identity integration test")
	}
	db, err := sql.Open("pgx", url)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	now := time.Now().UTC()
	phone := fmt.Sprintf("+1555%07d", now.UnixNano()%10000000)
	store := Store{DB: db}
	svc := Service{Store: store, HMACSecret: "integration-hmac-secret", DevOTPCode: "246810", Now: func() time.Time { return now }}
	handler := HTTPHandler{Service: svc}
	request := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/request", strings.NewReader(fmt.Sprintf("{\"phone\":\"%s\"}", phone)))
	requestResult := httptest.NewRecorder()
	handler.ServeHTTP(requestResult, request)
	if requestResult.Code != http.StatusAccepted {
		t.Fatalf("OTP request status=%d body=%s", requestResult.Code, requestResult.Body.String())
	}
	verify := httptest.NewRequest(http.MethodPost, "/v1/auth/otp/verify", strings.NewReader(fmt.Sprintf("{\"phone\":\"%s\",\"code\":\"246810\"}", phone)))
	verifyResult := httptest.NewRecorder()
	handler.ServeHTTP(verifyResult, verify)
	if verifyResult.Code != http.StatusOK {
		t.Fatalf("OTP verify status=%d body=%s", verifyResult.Code, verifyResult.Body.String())
	}
	var payload struct {
		AccessToken string `json:"access_token"`
		UserID      string `json:"user_id"`
	}
	if err := json.Unmarshal(verifyResult.Body.Bytes(), &payload); err != nil {
		t.Fatal(err)
	}
	if payload.AccessToken == "" || payload.UserID == "" {
		t.Fatal("verification did not return a session")
	}
	if _, err := store.Authenticate(context.Background(), payload.AccessToken, now); err != nil {
		t.Fatalf("new session is not valid: %v", err)
	}
	_, _ = db.ExecContext(context.Background(), `DELETE FROM momken.otp_challenges WHERE phone_e164=$1`, phone)
	_, _ = db.ExecContext(context.Background(), `DELETE FROM momken.users WHERE phone_e164=$1`, phone)
}
