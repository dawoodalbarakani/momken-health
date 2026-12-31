# Momken Health

Momken Health is a privacy-first digital health platform for individuals and healthcare providers, designed for Yemen first and extensible across the Arab region.

## Product scope
- Personal health: medical profile, conditions, allergies, medications, measurements, records, documents and appointments.
- Activity and wellness: activity, sleep, goals and supported Android health data.
- Provider services: a future provider portal for care workflows and consent-based access.
- Health information exchange: a future interoperability layer based on HL7 FHIR R4.

## Delivery strategy
1. Android personal health application and its secure personal health record.
2. Healthcare provider portal.
3. Consent-governed health information exchange.

## Technology
- Android: Kotlin, Jetpack Compose, Material 3.
- Backend: Go modular monolith, REST APIs and OpenAPI 3.1.
- Primary database: PostgreSQL.
- Local Android persistence: encrypted local vault using Android Keystore-backed key protection.
- Interoperability: HL7 FHIR R4 at the exchange boundary.

## Project principles
Privacy by design, offline-first behavior, Arabic-first UX with English support, accessibility, explicit consent, auditable access, and test-driven delivery.

See [AGENTS.md](AGENTS.md), [DESIGN.md](DESIGN.md), and [the architecture overview](docs/architecture/overview.md).

## Backend development
The Go API and PostgreSQL foundation lives in [`backend/`](backend/). See [`backend/README.md`](backend/README.md) for local setup, tests, migrations and health endpoints.

> Momken Health is a software platform, not a substitute for professional medical advice, diagnosis, or treatment. Clinical and regulatory requirements must be reviewed for each launch market.

## Android development
The Kotlin + Jetpack Compose app lives in `android/`. See [Android README](android/README.md) for local API configuration and SSH-forwarded physical-device testing. Run unit tests with `cd android && ./gradlew testDebugUnitTest`.

Local backend OTP testing uses the fixed code `246810` only when `APP_ENV=development`. The backend refuses this setting in any other environment. Do not use the development OTP in production.

## Contributing
Read [CONTRIBUTING.md](CONTRIBUTING.md) for branch, pull-request, testing and security requirements. The repository foundation and CI coverage are documented in [docs/engineering/repository-foundation.md](docs/engineering/repository-foundation.md).
