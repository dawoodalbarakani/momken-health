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

## Patient care collections

Authenticated patient endpoints expose `GET` and `POST` collections at `/v1/patient/appointments`, `/medications`, `/measurements`, and `/reminders`. They persist in `momken.patient_care_items` (migration `000005_create_patient_care_items`) and always derive `patient_id` from the authenticated session, never from the request body. Appointment `starts_at` and reminder `due_at` values must be RFC3339 timestamps. Measurement metrics are allow-listed and bounded. The development API remains bound to `127.0.0.1`; Android debug builds reach it through SSH local forwarding.

Care collection records also support patient-scoped `PUT /v1/patient/{collection}/{id}` and `DELETE /v1/patient/{collection}/{id}`. Updates and deletes include the authenticated user ID and collection kind in their SQL predicates; missing or non-owned records are returned as not found.

## Medicine catalog and equivalence safety

- `GET /v1/drugs/search?q=...` searches Arabic/English brand names, generic names and active ingredients.
- `GET /v1/drugs/barcode/{GTIN}` resolves an exact 8–14 digit GTIN/EAN/UPC package barcode. It does not infer a product from an image.
- `GET /v1/drugs/{product-id}/alternatives` returns only strict, verified equivalents.
- All routes require a patient session. Barcode matches identify catalog packages only; they are not prescribing instructions.
- Equivalence requires an exact match of active-ingredient set and each ingredient amount, normalized strength, dosage form and route. Both products must have verification timestamps and references, and their source must be explicitly activated in `momken.drug_reference_sources` after review. A merely valid HTTPS URL is not enough.
- Unknown or unreviewed sources never qualify. The source registry is intentionally empty until a regulator/government/recognized reference is reviewed and activated; do not bulk-import unverified medicine data or mark it verified by default.
- Image recognition of medicine packages is not part of this implementation.
