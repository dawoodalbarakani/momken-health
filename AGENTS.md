# Agent Instructions — Momken Health

## Mission
Build Momken Health as a secure, privacy-first digital health platform. Follow the approved architecture and phased delivery plan. Do not silently change product or security decisions.

## Approved product decisions
- Deployment: Hybrid (cloud, on-premise and hybrid).
- Identity: independent identity boundary; no mandatory Momken Identity dependency.
- Scope: medical health plus activity and wellness.
- AI: opt-in only, disabled by default, explicit purpose-specific consent, revocable.
- First platform: Android.
- Delivery order: (1) Android personal health product, (2) provider portal, (3) health information exchange.
- Backend database: PostgreSQL. Do not introduce SQLite as a backend database.
- Backend architecture: modular monolith first, with explicit module boundaries.
- No APK release, production deployment, public exposure, or destructive infrastructure action without explicit user approval.

## Required workflow
1. Read this file and DESIGN.md before changing the project.
2. Inspect the existing repository, toolchain, and conventions before choosing commands or adding dependencies.
3. Break work into small, independently verifiable tasks.
4. For every behavior change, use TDD: write a test that fails (RED), implement the smallest correct change (GREEN), then refactor and rerun tests.
5. Run focused tests during the task and the relevant full suite before marking it complete.
6. Review security, privacy, accessibility, localization and offline behavior for affected features.
7. Update documentation when architecture, contracts, setup, or behavior changes.
8. Commit after every completed task or phase. Use a concise Conventional Commit message. Do not combine unrelated tasks.
9. Report exactly what changed, tests actually run, results, commit SHA and any known limitation.
10. Never claim a test, build, deployment or integration succeeded unless it was actually executed and observed.

## Health-data safety
- Treat health, identity, medication, and device data as sensitive.
- Enforce authorization, patient ownership, consent and audit requirements server-side; UI checks are not security controls.
- Do not put health data, access tokens, secrets or personally identifying medical details in logs, analytics, crash reports or notification previews.
- Use TLS in transit, encryption at rest, managed key rotation and least privilege.
- Keep clinical records distinct from activity/wellness data and preserve source, measurement time, units and provenance.
- Never infer a diagnosis, prescribe treatment, or change medication/dosage through automation.
- AI features must not transmit health data to a model provider without specific, informed, revocable consent.

## Engineering boundaries
- Prefer small, cohesive modules and explicit interfaces.
- Version API contracts; publish OpenAPI 3.1.
- Make writes idempotent where retries are possible.
- Design sync for intermittent connectivity, duplicate delivery and conflict handling.
- Store timestamps in UTC and retain the originating timezone where clinically or operationally relevant.
- Use migrations for PostgreSQL schema changes; include rollback or forward-recovery notes.
- Avoid introducing external services until the need, data flow and operational owner are documented.

## Android
- Kotlin + Jetpack Compose + Material 3.
- Arabic-first, RTL/LTR, light/dark themes, scalable typography and accessible touch targets.
- Request permissions just in time; support partial grants, revocation and unavailable providers.
- Use Android Keystore-backed encryption for local sensitive data.
- Use WorkManager for deferrable reliable background work; justify exact alarms separately.

## Backend
- Go, PostgreSQL, REST and OpenAPI 3.1.
- Validate inputs at boundaries and return stable, documented error contracts.
- Apply tenant/patient ownership and consent checks on every protected resource.
- Keep audit events append-only and avoid sensitive payload duplication.

## Git discipline
- One task/phase per commit; no unrelated changes.
- Do not commit secrets, credentials, real patient records, generated APKs, local databases, or environment files.
- Keep CI/CD disabled unless the user explicitly asks to enable it.

## Android module
- Android application source is in `android/` and uses Kotlin, Jetpack Compose and Material 3.
- Run Android unit tests with `cd android && ./gradlew testDebugUnitTest`.
- Do not create APKs, release builds, or install artifacts unless the user explicitly approves.
- Debug API URL is configurable through `-PapiBaseUrl=...`; emulator default is `http://10.0.2.2:18083/`.
- Fixed development OTP is `246810`, backend-only and accepted exclusively with `APP_ENV=development`. Never enable it in staging or production.
- Access tokens must remain encrypted with Android Keystore-backed AES-GCM storage. Never log or expose tokens.