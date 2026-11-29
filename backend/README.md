# Momken Health Backend

Go modular-monolith API foundation for Momken Health.

## Requirements
- Go 1.22+
- Docker Engine and Docker Compose plugin

## Local development

1. Create a private local environment file:

   ```sh
   cp .env.example .env
   ```

2. Set a unique development-only PostgreSQL password in `.env` and make the `DATABASE_URL` password match it. Keep `.env` private; it is ignored by Git.
3. Start PostgreSQL:

   ```sh
   docker compose up -d postgres
   ```

4. Run tests and static analysis:

   ```sh
   go test ./...
   go vet ./...
   ```

5. Start the API (binds to loopback only):

   ```sh
   set -a && . ./.env && set +a
   PORT=18082 go run ./cmd/api
   ```

The PostgreSQL container is published only on `127.0.0.1:55434`; the API is published only on `127.0.0.1` and defaults to port `8080`. Choose another unused local port when needed.

## Health endpoints
- `GET /health/live` — process liveness.
- `GET /health/ready` — readiness including a PostgreSQL ping.

## Phone OTP identity (task 3)

- `POST /v1/auth/otp/request` accepts `{ "phone": "+967..." }` and returns `202` without echoing the phone or OTP.
- `POST /v1/auth/otp/verify` accepts `{ "phone": "+967...", "code": "123456" }` and returns a bearer session.
- `GET /v1/me` requires `Authorization: Bearer <token>` and returns the authenticated user ID and server-assigned roles.
- `POST /v1/auth/logout` revokes the current bearer session.
- Configure `OTP_HMAC_SECRET` with at least 32 random characters. The example file intentionally contains only a placeholder.
- SMS delivery is not enabled until an SMS provider adapter and credentials are configured. In that state, OTP requests fail closed with HTTP 503; no development OTP is exposed.

## Database migrations
Versioned SQL migrations are embedded from `internal/database/migrations` and applied transactionally at API startup. Applied versions are recorded in `momken.schema_migrations`. The initial migration creates an append-oriented audit event table; application-level audit writes and access policies will be implemented in their dedicated feature task.

## Safety
This is a development foundation. It is not a production deployment. Do not use real patient data. Production hardening, secret management, TLS termination, backup/restore and legal/clinical review are separate acceptance gates.

## Local development OTP

The local development launcher `python3 dev-run.py` reads the ignored `.env` file without evaluating it as shell code and starts the API on port 18083 by default. It enables the fixed code `246810` only when `APP_ENV=development`. The code is not returned by the API and is never logged. The OTP still expires after five minutes, is stored as an HMAC digest, is one-time, and is subject to the normal request and verification limits.

Never set `DEV_OTP_CODE` outside local development. The config loader rejects it unless `APP_ENV=development`.

### Patient profile API

- `GET /v1/patient/profile` returns the profile owned by the authenticated bearer session; a new patient receives an empty profile.
- `PUT /v1/patient/profile` creates or updates the current patient's profile. The API derives `user_id` from the verified session and rejects client-supplied ownership fields.
- Profile fields: `full_name`, `date_of_birth` (ISO `YYYY-MM-DD`), `sex`, `blood_type`, `height_cm`, `weight_kg`, `emergency_contact_name`, `emergency_contact_phone`, `allergies`, and `conditions`.
- Profile data is stored in PostgreSQL `momken.patient_profiles`, keyed by the patient user UUID; no client-selected patient identifier is accepted.

## Patient health data

- `GET /v1/patient/dashboard`: session-bound health summary, BMI derived from profile height/weight, allergy/condition summary and record count.
- `GET /v1/patient/records`: up to 100 most recent medical records for the authenticated patient.
- Migration `000004_create_health_data` adds patient-scoped medical records and timestamped health measurements. Patient endpoints are read-only for records/measurements; records must be populated through authorized clinical workflows.
