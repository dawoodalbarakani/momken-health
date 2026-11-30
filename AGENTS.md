# AGENTS.md — Momken Health

Repository-level engineering contract for all agents and contributors. Read this file and `DESIGN.md` before changing code. More specific `AGENTS.md` files apply to their subtrees; reconcile them with these product, privacy and security requirements rather than silently weakening them.

## 1. Product mission and approved decisions

Build Momken Health as a privacy-first personal health and healthcare interoperability platform, starting in Yemen and designed for Arabic-speaking markets.

- Product domains: personal medical health, activity and wellness, provider workflows and (later) health information exchange.
- Delivery order: (1) Android personal health product, (2) provider portal, (3) consent-governed health information exchange.
- Deployment target: cloud, on-premise and hybrid; keep deployment profiles configurable.
- Identity: independent Momken Health identity/session boundary. Do not make Momken Identity a mandatory dependency.
- AI: opt-in, purpose-specific and disabled by default. A development-only demo-agent login is not permission to send health data to an AI provider or enable AI features.
- Backend: Go modular monolith, REST/OpenAPI 3.1 and PostgreSQL. Do not introduce SQLite as the backend database.
- Android: Kotlin, Jetpack Compose and Material 3.
- Web administration: Next.js App Router, React, TypeScript, Tailwind CSS v4 and the existing shadcn/ui component system.
- Arabic is the default product language; English is supported. Correct RTL/LTR behavior is required.
- Do not silently change product scope, data ownership, consent, identity, security or deployment decisions.
- No public exposure, production deployment, APK/AAB release, signing, destructive infrastructure operation or paid external integration without explicit user approval.

## 2. Repository map and ownership

- `android/` — Android personal health application.
- `backend/` — Go API, domain modules, PostgreSQL access and versioned migrations.
- `web/admin/` — internal administration portal. It is currently a separate Git worktree/repository; inspect its own `git status` before touching it. The project root itself may not be a Git repository. Never initialize a new repository or commit unrelated existing work without approval.
- `contracts/` — versioned API contracts, including OpenAPI documents.
- `docs/architecture/` — architecture decisions and system boundaries.
- `docs/roadmap/` — phased delivery and acceptance criteria.
- `docs/security/` — security and privacy baselines.
- `artifacts/` — reviewed design/build artifacts; never put secrets or real patient data here.
- `AGENTS.md` — repository-level engineering instructions.
- `DESIGN.md` — product, UX and visual-system source of truth.

Keep code in the module that owns the behavior. Avoid premature microservices and moving route-specific web code into shared components until it is genuinely reused.

## 3. Required engineering workflow

1. Read this file, `DESIGN.md`, and the nearest scoped `AGENTS.md` before implementation.
2. Inspect source, tests, dependencies, runtime configuration and Git status before editing. Preserve unrelated user changes and local work.
3. State acceptance criteria and split work into small, independently verifiable tasks.
4. For every behavior change, use TDD: add a failing test (RED), implement the smallest correct change (GREEN), then refactor and rerun tests.
5. Run focused tests first, then relevant full test/build/lint checks. Do not run release packaging or deploy unless explicitly approved.
6. Review security, privacy, patient ownership, consent, accessibility, Arabic/English localization, RTL/LTR, offline behavior and failure states for affected features.
7. Update `DESIGN.md`, architecture docs, API contracts and operational docs when product behavior or architecture changes.
8. Keep changes scoped. Do not delete template/source files, backups, data or infrastructure just to simplify a task.
9. Commit only when the target repository is clear and the task is complete. Use one focused Conventional Commit per phase. Never stage or commit unrelated pre-existing changes. If the relevant source tree has no Git repository, report that rather than initializing one.
10. Report files changed, commands actually run, observed results, commit SHA if one exists, and remaining limitations. Never claim unobserved success.

## 4. Health-data safety and privacy

Health, identity, medication, measurement, document, consent and device-linked data are sensitive.

- Enforce authentication, authorization, patient ownership, tenant boundaries and consent on the server for every protected read/write/export/share operation. UI visibility and route guards are not security controls.
- Never put health data, phone numbers, access tokens, secrets or patient-identifying details in logs, analytics, crash reports, test fixtures, screenshots or notification previews.
- Never print `.env`, token, key, certificate or credential contents. Inspect key names/status only when necessary.
- Use TLS in transit, encryption at rest, managed secrets and key rotation, least privilege and short-lived scoped access to private documents.
- Keep clinical data separate from activity/wellness data. Preserve author, source, provenance, measurement time, received time, timezone and units.
- Do not infer diagnoses, prescribe treatment, or change medication/dosage through automation.
- AI must not receive health data without separate informed, purpose-specific and revocable consent that names the provider and recipient scope.
- Audit sensitive access and sharing with append-only events; avoid duplicating sensitive payloads in audit metadata.
- Development fixtures must be synthetic. Never use real patient records for testing.

## 5. Backend engineering rules

- Go module: `backend/`; PostgreSQL is the authoritative server-side store.
- Keep modular-monolith boundaries explicit. Current packages include `identity`, `patient`, `care`, `activity`, `drugs`, `database`, `config` and `httpapi`.
- Keep handlers thin; domain rules belong in cohesive services/modules and persistence behind explicit stores/interfaces.
- Validate input at API boundaries and return stable, documented error contracts. Version and maintain OpenAPI 3.1 contracts under `contracts/`.
- Derive patient ownership from the authenticated session, never from client-supplied patient IDs.
- Make retryable writes idempotent where appropriate. Handle duplicate delivery and concurrency safely.
- Use versioned PostgreSQL migrations. Include down migration or documented forward-recovery steps; never edit an already-applied migration to change deployed schema history.
- Store instants in UTC and preserve originating timezone where clinically or operationally relevant.
- Keep the API bound to loopback in local development unless an approved deployment profile requires otherwise.
- Do not add Redis, queues, external storage, SMS providers or other services without a documented need, data flow and operational owner.

Useful checks:

```bash
cd backend
go test ./...
go vet ./...
```

Run PostgreSQL integration tests only with an explicitly configured disposable test database; never point tests at production or personal data.

## 6. Android engineering rules

- Kotlin + Jetpack Compose + Material 3; follow `DESIGN.md`.
- Arabic-first, correct RTL/LTR, light/dark themes, scalable typography and accessible touch targets.
- Request permissions just in time. Handle denial, partial grants, revocation and unavailable providers.
- Protect local sensitive data with Android Keystore-backed encryption. Never log or expose session tokens.
- Use WorkManager for deferrable reliable background work; justify exact alarms separately.
- Keep network/data access out of composables; use repositories and view models consistent with the current app structure.
- Preserve offline safety and avoid silent overwrites of clinician-authored data.
- Debug-only cleartext networking and development OTP must never leak into release variants.

Useful check:

```bash
cd android
./gradlew testDebugUnitTest
```

Do not create APK/AABs, sign, install or publish release artifacts unless explicitly approved.

## 7. Web administration rules

- Work within `web/admin/` and read its `AGENTS.md` before changing the portal. Its Next.js agent-generated guidance and local shadcn instructions apply.
- Keep route-specific UI co-located with its route. Reuse the dashboard shell and semantic theme tokens. Do not modify protected `src/components/ui/` wrappers unless explicitly requested and permitted by scoped instructions.
- Use strict TypeScript, existing `@/` aliases and Biome formatting. Avoid `any` and unnecessary dependencies.
- Keep Server Components by default; isolate browser state and event handling in Client Components.
- Locale defaults to Arabic, English is optional; keep `lang`, `dir`, layout mirroring, dates and number formatting synchronized.
- The demo AI-agent account is development-only and read-only. Enforce permissions in backend middleware; hiding links or redirecting in the browser is supplementary only. It must not gain platform-admin or patient-data access.
- Never use mock health metrics to imply real patient data. Label demo/simulated content clearly.

Useful checks (when requested or needed to validate a code change):

```bash
cd web/admin
npx tsc --noEmit
npx biome check .
npm run build
```

The frontend repository currently has extensive pre-existing changes. Inspect and preserve them; do not reset, clean, checkout or stage the entire worktree.

## 8. API, localization and accessibility

- Keep request/response contracts documented and backward compatibility deliberate.
- Return no-store headers for authenticated identity and sensitive health responses where appropriate.
- Arabic-first means complete user-facing labels, validation, empty/loading/error states and notifications—not merely changing document direction.
- Preserve LTR rendering for phone numbers, codes, IDs, barcodes and technical values inside RTL layouts.
- Support screen readers, keyboard/switch navigation, visible focus, sufficient contrast and scalable text. Do not encode status by color alone.
- Every data-driven screen must handle loading, empty, populated, offline, permission-denied, partial-permission, error, stale-data and retry states as applicable.

## 9. Environment and development safety

- Keep `.env`, `.env.*`, `local.properties`, signing files, private keys and local databases out of version control.
- Read configuration from documented environment variables; do not hardcode credentials or OTPs.
- Development OTP is accepted only when `APP_ENV=development`; configuration must reject it in every other environment. Never enable it in staging or production, and never echo or log it.
- Android debug local API forwarding and admin frontend API proxy ports are development configuration, not production contracts. Confirm current runtime configuration before assuming a port or service is active.
- Keep CI/CD disabled unless explicitly requested.
- Use the approved `momken-build -- <command>` wrapper for heavy remote builds when available; do not run competing heavy builds concurrently.
