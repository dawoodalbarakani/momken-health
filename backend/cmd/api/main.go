package main

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/dawoodalbarakani/momken-health/backend/internal/activity"
	"github.com/dawoodalbarakani/momken-health/backend/internal/appointments"
	"github.com/dawoodalbarakani/momken-health/backend/internal/care"
	"github.com/dawoodalbarakani/momken-health/backend/internal/config"
	"github.com/dawoodalbarakani/momken-health/backend/internal/database"
	"github.com/dawoodalbarakani/momken-health/backend/internal/drugs"
	"github.com/dawoodalbarakani/momken-health/backend/internal/healthconnect"
	"github.com/dawoodalbarakani/momken-health/backend/internal/httpapi"
	"github.com/dawoodalbarakani/momken-health/backend/internal/identity"
	"github.com/dawoodalbarakani/momken-health/backend/internal/journal"
	"github.com/dawoodalbarakani/momken-health/backend/internal/patient"
	"github.com/dawoodalbarakani/momken-health/backend/internal/syncvault"
)

type sqlPinger struct{ db *sql.DB }

func (p sqlPinger) Ping(ctx context.Context) error { return p.db.PingContext(ctx) }

func main() {
	logger := slog.New(slog.NewJSONHandler(os.Stdout, nil))
	cfg, err := config.Load()
	if err != nil {
		logger.Error("invalid configuration", "error", err)
		os.Exit(1)
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()
	db, err := database.Open(ctx, cfg.DatabaseURL)
	if err != nil {
		logger.Error("database connection failed", "error", err)
		os.Exit(1)
	}
	defer db.Close()
	if err := database.ApplyMigrations(ctx, db); err != nil {
		logger.Error("database migrations failed", "error", err)
		os.Exit(1)
	}

	server := &http.Server{
		Addr:              "127.0.0.1:" + cfg.Port,
		Handler:           newRouter(db, cfg.OTPHMACSecret, cfg.DevOTPCode, cfg.WhatsAppAPIKey),
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       10 * time.Second,
		WriteTimeout:      10 * time.Second,
		IdleTimeout:       60 * time.Second,
	}
	go func() {
		logger.Info("API server starting", "port", cfg.Port)
		if err := server.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			logger.Error("API server failed", "error", err)
			stop()
		}
	}()
	<-ctx.Done()
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := server.Shutdown(shutdownCtx); err != nil {
		logger.Error("graceful shutdown failed", "error", err)
	}
}

func newRouter(db *sql.DB, otpSecret, devOTPCode, whatsappAPIKey string) http.Handler {
	mux := http.NewServeMux()
	mux.Handle("/health/", httpapi.NewHealthHandler(sqlPinger{db: db}))
	store := identity.Store{DB: db}
	var sms identity.SMSDelivery
	if whatsappAPIKey != "" {
		sms = identity.MomkenWhatsAppDelivery{APIKey: whatsappAPIKey}
	}
	auth := identity.HTTPHandler{Service: identity.Service{Store: store, SMS: sms, HMACSecret: otpSecret, DevOTPCode: devOTPCode}}
	mux.Handle("/v1/auth/", auth)
	mux.Handle("/v1/auth/logout", identity.LogoutHandler{Store: store})
	mux.Handle("/v1/patient/profile", identity.RequireSession(store, identity.RequireRoles("patient")(patient.Handler{Store: patient.SQLStore{DB: db}})))
	mux.Handle("/v1/patient/sync/", identity.RequireSession(store, identity.RequireRoles("patient")(syncvault.Handler{Store: syncvault.SQLStore{DB: db}})))
	healthData := identity.RequireSession(store, identity.RequireRoles("patient")(patient.HealthDataHandler{Store: patient.SQLHealthDataStore{DB: db}}))
	mux.Handle("/v1/patient/dashboard", healthData)
	mux.Handle("/v1/patient/records", healthData)
	mux.Handle("/v1/patient/activity", identity.RequireSession(store, identity.RequireRoles("patient")(activity.Handler{Store: activity.SQLStore{DB: db}})))
	journalHandler := identity.RequireSession(store, identity.RequireRoles("patient")(journal.Handler{Store: journal.SQLStore{DB: db}}))
	mux.Handle("/v1/patient/journal", journalHandler)
	mux.Handle("/v1/patient/journal/", journalHandler)
	drugHandler := identity.RequireSession(store, identity.RequireRoles("patient")(drugs.Handler{Store: drugs.SQLStore{DB: db}}))
	adminDrugHandler := identity.RequireSession(store, identity.RequireAdminOrDemoDevelopment(os.Getenv("APP_ENV") == "development")(drugs.AdminHandler{DB: db}))
	mux.Handle("/v1/admin/", adminDrugHandler)
	mux.Handle("/v1/drugs/search", drugHandler)
	mux.Handle("/v1/drugs/barcode/", drugHandler)
	mux.Handle("/v1/drugs/", drugHandler)
	healthConnectHandler := identity.RequireSession(store, identity.RequireRoles("patient")(healthconnect.Handler{Store: healthconnect.SQLStore{DB: db}}))
	mux.Handle("/v1/patient/health-connect", healthConnectHandler)
	mux.Handle("/v1/patient/health-connect/", healthConnectHandler)
	appointmentHandler := appointments.Handler{Store: appointments.SQLStore{DB: db}}
	patientAppointments := identity.RequireSession(store, identity.RequireRoles("patient")(appointmentHandler))
	clinicianAppointments := identity.RequireSession(store, identity.RequireRoles("clinician", "provider_admin")(appointmentHandler))
	mux.Handle("/v1/patient/providers", patientAppointments)
	mux.Handle("/v1/patient/providers/", patientAppointments)
	mux.Handle("/v1/patient/bookings", patientAppointments)
	mux.Handle("/v1/patient/bookings/", patientAppointments)
	mux.Handle("/v1/clinician/profile", clinicianAppointments)
	mux.Handle("/v1/clinician/availability", clinicianAppointments)
	mux.Handle("/v1/clinician/availability/", clinicianAppointments)
	mux.Handle("/v1/clinician/bookings", clinicianAppointments)
	mux.Handle("/v1/clinician/bookings/", clinicianAppointments)
	careHandler := identity.RequireSession(store, identity.RequireRoles("patient")(care.Handler{Store: care.SQLStore{DB: db}}))
	mux.Handle("/v1/patient/appointments", careHandler)
	mux.Handle("/v1/patient/medications", careHandler)
	mux.Handle("/v1/patient/measurements", careHandler)
	mux.Handle("/v1/patient/reminders", careHandler)
	mux.Handle("/v1/patient/appointments/", careHandler)
	mux.Handle("/v1/patient/medications/", careHandler)
	mux.Handle("/v1/patient/measurements/", careHandler)
	mux.Handle("/v1/patient/reminders/", careHandler)
	mux.Handle("/v1/patient/goals", careHandler)
	mux.Handle("/v1/patient/goals/", careHandler)
	mux.Handle("/v1/me", identity.RequireSession(store, http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		user, _ := identity.UserFromContext(r.Context())
		w.Header().Set("Content-Type", "application/json")
		w.Header().Set("Cache-Control", "no-store")
		_ = json.NewEncoder(w).Encode(map[string]any{"user_id": user.ID, "roles": user.Roles})
	})))
	return mux
}
