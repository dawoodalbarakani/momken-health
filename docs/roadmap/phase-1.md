# Phase 1 — Android Personal Health Product

## Goal
Deliver a complete Android personal health application and secure personal health record, backed by the Go API and PostgreSQL.

## Work packages
1. Repository foundation, engineering instructions and architecture/design documentation.
2. Go service foundation, PostgreSQL migrations, configuration and health endpoints.
3. Independent identity, sessions, onboarding and authorization.
4. Patient profile, emergency contacts, conditions and allergies.
5. Medication catalog, schedules, dose logs and reminders.
6. Vital measurements, units, source and provenance.
7. Activity, sleep and goals.
8. Health Connect and Android sensor integrations with permission lifecycle support.
9. Labs, vaccinations, procedures and secure medical documents.
10. Appointments, notifications and home dashboard.
11. Encrypted offline-first storage and reliable sync.
12. Consent, sharing, audit, export and deletion workflows.
13. Opt-in AI foundation, disabled by default.
14. Arabic/English, RTL/LTR, themes, accessibility, security and end-to-end acceptance.

## Definition of done for each task
- Acceptance criteria are documented.
- Behavior changes have tests written before implementation.
- Focused tests pass; relevant full suite passes.
- Security, privacy, localization and offline implications are reviewed.
- Documentation and API contracts are updated where needed.
- A dedicated commit is created and its SHA recorded.

## Phase acceptance gate
- All planned screens and core workflows are implemented and connected to the backend.
- PostgreSQL migrations and backup/restore procedures are verified.
- Authorization, patient ownership and consent are enforced server-side.
- Medical and wellness data boundaries are maintained.
- Medication schedules handle timezone changes, reboot and duplicate delivery.
- Health Connect handles partial permissions and revocation.
- Offline sync avoids silent loss and duplicate records.
- Documents are private and access-controlled.
- Arabic/English and accessibility checks pass.
- AI remains disabled unless the user explicitly opts in.
- Security and privacy review findings are resolved or documented with explicit blockers.

No APK release or production deployment is included without separate user approval.

## Task 3 acceptance notes
- [x] Independent phone-based identity with E.164 validation and OTP request/verify API.
- [x] Five-minute OTP expiry, one-time consumption, HMAC digest storage, bounded attempts and issuance throttling.
- [x] Opaque 30-day bearer sessions with hashed-at-rest tokens and revocation.
- [x] Server-side `patient` role assignment, session middleware and role guard primitives.
- [ ] Production SMS provider selection and delivery integration (requires provider credentials and sender registration).
- [ ] Android registration/login screens and secure token persistence (next Android work package within task 3).

## Android phone-authentication implementation
- [x] Kotlin + Jetpack Compose Material 3 Arabic-first phone and OTP screens.
- [x] E.164 normalization for Yemen numbers and six-digit OTP input validation.
- [x] API integration for OTP request, verification, current session sign-in, and server-side logout.
- [x] AES-GCM encrypted session storage backed by Android Keystore.
- [x] Debug-only OTP hint and emulator / SSH-forwarded API base URL configuration.
- [ ] Physical-device UI walkthrough and production SMS provider integration remain pending.

### Patient profile foundation (implemented)

- Added PostgreSQL-backed `momken.patient_profiles` with a one-to-one foreign key to the authenticated patient account.
- Added session-protected GET/PUT profile endpoints. Ownership is always taken from the verified bearer session, never from the request body.
- Added Android Arabic-first profile editing and load/save integration for the active or restored session.
- Android native ABI filter is restricted to `arm64-v8a`.

### Patient home and health records
- [x] Session-bound health dashboard with profile-derived BMI and health summary.
- [x] Patient-scoped medical-record listing with an explicit empty state.
- [x] Arabic RTL / English LTR in-app language switching for authentication and patient surfaces.
- [ ] Clinical/provider workflows to ingest and verify medical records and measurements.
