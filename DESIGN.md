# Momken Health — Product & Design System

## Product direction
A trusted personal health companion and healthcare interoperability platform, beginning in Yemen and designed for expansion across Arabic-speaking markets. The product combines a personal medical record with activity and wellness while preserving a strict boundary between the two domains.

## Experience principles
1. Health clarity: show what a measurement or record means, its unit, source and timestamp.
2. Trust before engagement: privacy, consent and transparency are visible product behaviors.
3. Arabic first: Arabic is a first-class language, with correct RTL layout; English LTR is equally supported.
4. Calm and accessible: clear hierarchy, readable typography, restrained color, accessible contrast and touch targets.
5. Offline resilient: core personal-record workflows remain useful with intermittent connectivity.
6. Progressive disclosure: show the most relevant summary first; keep detailed clinical context available without crowding.
7. No false certainty: distinguish user-entered, device-measured, imported and clinician-authored information.

## Visual foundation
- Native Android UI: Jetpack Compose + Material 3.
- Typeface: IBM Plex Sans Arabic with suitable Latin fallback.
- Light and dark themes with semantic color tokens.
- Consistent spacing, shape, elevation, icon sizing and motion tokens.
- Use Apple Health as inspiration for information clarity and calm presentation; do not copy its proprietary UI or assets.
- Charts must label units, time ranges and data provenance; avoid misleading scales.

## Navigation model (current Android 0.3.0)
- Compact-width bottom navigation: Home, Health Records and Services, with icon-only presentation and localized TalkBack labels.
- App Switcher: a fourth bottom-navigation action that opens a Material 3 modal sheet for secondary destinations (Health Profile, Planner, Activity, Drug Catalog, Medication Management and Settings).
- Expanded-width navigation must adapt to a rail or drawer rather than stretching the compact bottom bar.

The App Switcher uses a two-column grid of full-width, descriptive destination cards. Each card exposes its title and supporting description in Arabic and English; iconography is decorative to assistive technology. Entry motion is a brief, bounded stagger and must not delay interaction.

## Domain separation
- Medical: conditions, allergies, medications, vitals, labs, procedures, vaccinations, clinical documents and appointments.
- Wellness: activity, steps, exercise, sleep and goals.
- Shared identity and consent services must not erase the different data sensitivity, ownership and provenance rules.

## Required screen states
Every data-driven screen must consider loading, empty, populated, offline, permission-denied, partial-permission, error, stale-data and retry states where applicable.

## Accessibility and localization
- Support screen readers, scalable text, keyboard/switch navigation and sufficient contrast.
- Do not encode meaning by color alone.
- Use localized date, number and unit formatting; store canonical values with explicit units.
- Mirror layout for RTL while preserving the expected direction of numbers, codes and identifiers.

## Privacy UX
- Explain why each permission is requested at the point of use.
- Provide clear consent scope, recipient, purpose, expiry and revocation.
- Never expose sensitive medical details in lock-screen notifications by default.

## Android UI system — version 0.2.0

### Foundation
- Native implementation: Kotlin, Jetpack Compose and Material 3.
- Arabic-first layout with RTL/LTR switching; IBM Plex Sans Arabic is bundled locally in Regular, Medium, SemiBold and Bold weights (IBM Plex font license is stored in `android/app/src/main/assets/fonts/LICENSE.txt`).
- Semantic palette: ink `#183331`, teal action `#087E80`, canvas `#F4F7F6`, soft teal `#E8F3F1`, border `#DCE6E3`, muted text `#607471`.
- Spacing follows a 4dp base (4, 8, 12, 16, 24, 32dp); cards use 18–24dp radii and controls use 14–16dp radii.
- Surfaces remain predominantly neutral; teal is reserved for primary actions, selected states and small health accents. Avoid decorative gradients, excessive shadows and color-only status cues.

### Shared components
- `HealthTextField`: visible label, optional placeholder and supporting text, explicit keyboard type, multi-line mode and error state.
- `HealthSectionTitle`: consistent section heading and optional trailing action/metadata.
- `HealthIconTile`: compact semantic glyph tile with a restrained background tint.
- `PrimaryAction`: full-width 52dp primary action with loading and disabled states.
- `MetricCard`, `SummaryCard`, `QuickActionCard`: shared data card patterns with consistent hierarchy and spacing.

### App entry and release notes
- Android 12+ system splash uses the Momken Health icon and neutral canvas; the Compose splash provides the matching brand lockup on earlier Android versions.
- What's New is presented as a dismissible Material 3 modal bottom sheet after sign-in, once per app version. The seen version is stored in UI preferences; it contains no patient data.

### Home and records
- Home prioritizes the recorded BMI and record count, then quick access, latest available measurements, allergies and conditions.
- Missing measurements render as an em dash; the UI does not synthesize values or provide clinical interpretation.
- Medical records support local text search and type filters; search includes title, record type, facility, clinician, date and summary.
- No trend chart is shown until a time-series endpoint with timestamps, units and provenance is available.

### Form behavior
- Numeric fields use decimal keyboards; phone fields use phone keyboards; long clinical notes use multi-line fields.
- Supporting copy clarifies expected formats and that conditions should be clinician-diagnosed. Client-side input remains an aid only; backend validation and authorization remain authoritative.

### Interaction refinements — 0.2.1
- Tapping a medical record opens a native Material 3 modal bottom sheet with its date, facility, clinician and summary. It is read-only and dismissible by drag, outside tap or Close.
- Sex and blood type use controlled choice menus with canonical values; this avoids spelling variations in patient-entered data.
- Date of birth accepts the optional `YYYY-MM-DD` shape; malformed input is highlighted and profile saving is disabled until corrected. Server validation remains authoritative for calendar validity and all other profile constraints.
- Form supporting text uses the error semantic token when a field is invalid.
- Taste Skill 2.5.1 was reviewed and applied as product-design guidance (single visual system, plain-language hierarchy, deliberate spacing, accessible control sizing and restrained motion). Its HTML/CSS page gate is not applicable to this native Compose app; Android Gradle/unit checks are the relevant verification path.


### Home and measurement timeline — 0.2.2
- Home metric loading uses neutral skeleton cards while the first dashboard response is pending; it does not substitute sample values.
- Dashboard API includes up to 500 measurements from the last 90 days, ordered newest-first, with value, unit, timestamp and source.
- The timeline is intentionally gated to explicit source identifiers `clinical`, `provider_verified`, and `device_verified`, finite values, non-empty units and parseable ISO timestamps. Manual/unverified or malformed entries remain out of the timeline.
- No clinical interpretation, target range, or trend judgement is inferred from the timeline.

### Health services hub — 0.3.0 (in progress)
- Added a dedicated Services destination with a bilingual, filterable catalog of 22 areas: appointments, medications, vaccinations, laboratory results, imaging, procedures, activity, sleep, nutrition, reminders, care plans, consent/privacy, vital signs, allergies, conditions, documents, care providers, connected devices, family sharing, insurance, emergency card and wellness goals.
- Each feature has a dedicated detail destination with clear simulation-mode disclosure. Demo entries added by the user remain in the current screen session only; they are not persisted or transmitted.
- These screens are a UI/API integration scaffold, not a substitute for clinical workflows. No diagnosis, medication recommendation, booking, reminder delivery or data sharing is performed by this simulation.
- Added catalog validation tests and Compose previews for Arabic, English and medication detail.

### Appointment and medication workflows — initial prototype (superseded)
- The first UI prototype used session-only appointment and medication drafts with ISO date / 24-hour time validation and explicit non-prescribing language.
- That prototype persistence model was superseded by the authenticated patient-care APIs documented below. Do not treat the original session-only behavior as the current persistence contract.
- The app must continue to make clear that it does not recommend medication or dosage and that an appointment draft is not a confirmed booking.

### Development backend over SSH local forwarding — 0.3.0
- Debug APK defaults to http://127.0.0.1:18083/, intended for an SSH local-forward on the Android phone: local 18083 to server 127.0.0.1:18083.
- Cleartext HTTP is permitted only in the debug manifest overlay; release builds retain secure network defaults and the HTTPS API base URL.
- Backend remains bound to loopback on the VPS; no public API port is opened. PostgreSQL readiness endpoint returns ready.

## Patient care APIs and settings (2026-11-30)

- Patient care collections are served by authenticated Go endpoints: `GET/POST /v1/patient/appointments`, `/medications`, `/measurements`, and `/reminders`.
- Records are stored in PostgreSQL `momken.patient_care_items` (migration `000005`). Every query and insert is scoped to the authenticated session user; client-supplied patient IDs are rejected.
- Appointments, medications, vital measurements and reminders in the Android app now load from and save to these APIs. The debug build continues to use `http://127.0.0.1:18083/` through the existing SSH local forward; the API listener remains loopback-only.
- Settings is a dedicated bottom-navigation destination. Language uses the app-wide preference; notification and care-reminder toggles persist locally. Reminder delivery is implemented through WorkManager and observes notification preferences and Android notification permission, as detailed below.
- `HealthModalSheet` standardizes modal surfaces: white surface, 28dp top corners, Momken border/drag handle, safe-area and keyboard insets, consistent header and close affordance. It is used by service info/add, settings privacy, records details and What's New.

## Care record management and reminder delivery (2026-11-30)

- Patient care API now supports scoped `PUT /v1/patient/{collection}/{id}` and `DELETE /v1/patient/{collection}/{id}` for all four collections. SQL update/delete predicates include patient ID and collection kind; unknown or cross-patient IDs return not found.
- Android care lists expose edit/delete actions in the shared modal sheet. Edits retain the non-editable clinical attributes and update the editable title/medication dose; delete requires confirmation.
- Reminder records schedule a unique WorkManager one-time task using the saved RFC3339 due time. The worker persists across app restarts/reboots, checks local notification preferences and Android notification permission, then displays a localized notification. Editing reschedules; deleting cancels the scheduled task.
- Android declares `POST_NOTIFICATIONS` and requests it when the user creates a reminder on Android 13+. Notification scheduling is local to the phone; the server remains the source of truth for reminder records.

---

## Platform architecture and experience update — 2026-12-01

This section records current product boundaries and the implemented development foundation. It does not imply that every future clinical, provider or interoperability workflow is complete or production-ready.

### Product surfaces and delivery boundaries

1. **Android personal health app (primary product surface):** patient-owned profile and care information, medical-record views, activity and wellness surfaces, reminders and the medicine catalog. Native UI uses Compose and Material 3.
2. **Administration portal (internal operational surface):** a separate web app under `web/admin/` for platform overview, user/account review, patient directory, audit events, drug reference-source verification and staged medicine-import review. It is not the patient-facing provider portal and must not become a back door into patient records.
3. **Go API:** a modular monolith under `backend/`, with PostgreSQL migrations and server-enforced session, role and ownership boundaries.
4. **Future provider portal and FHIR exchange:** later delivery phases. Keep their contracts and consent boundaries explicit; do not represent the current admin portal as a provider clinical workspace or a complete health information exchange.

### Web administration visual and interaction system

- Framework: Next.js App Router, React, strict TypeScript, Tailwind CSS v4 and the repository's shadcn/ui components. Reuse existing theme tokens, dashboard shell, sidebar, cards, tables, dialogs and form primitives.
- Language: Arabic is the default. English is available through a persistent locale preference. Switching locale updates document language and direction (`ar`/RTL, `en`/LTR) without requiring a new sign-in.
- Typography: IBM Plex Sans Arabic is the primary Arabic-capable family, with the configured Latin/system fallback. Keep technical identifiers, phone numbers, barcodes and code values directionally isolated where necessary.
- Layout: responsive and mobile-first. Keep navigation compact, page titles and action hierarchy clear, and dense operational tables usable on narrow screens.
- Content: use explicit labels and meaningful empty/loading/error states. Distinguish real API values from demo/simulated content. Never fabricate operational or clinical metrics.
- Current admin pages: Overview, Users & Access, Patient Profiles, Audit Log, Reference Sources and Import Reviews. Add pages only when their API, authorization and acceptance criteria are defined.

### Development-only demo agent access

- The demo agent is a restricted development identity for validating the admin overview experience; it is not a general AI integration and does not enable model-provider data transfer.
- Its backend role is `demo_agent`. The server must enforce read-only access to the explicitly permitted overview resource and deny other admin resources and all mutations.
- The browser may hide navigation and show a read-only banner, but client-side checks are never authoritative.
- The demo login endpoint must remain unavailable unless the backend is explicitly configured for development. Do not enable development OTP/demo identity in staging or production.
- Do not display patient-level or medical-record data in the demo overview. Use aggregate operational counts only where the API is authorized to expose them.

### Current backend module and data boundaries

- `identity`: OTP challenge, session lifecycle, role assignment and request authentication.
- `patient`: patient profile and health-data/dashboard access.
- `care`: patient-owned appointments, medications, measurements and reminders.
- `activity`: activity-domain endpoints and storage.
- `drugs`: medicine catalog, barcode lookup, equivalence checks, reference-source registry and staged imports.
- `database`: PostgreSQL connection and ordered SQL migrations.
- `config` / `httpapi`: validated runtime configuration and health endpoints.

All patient-scoped operations derive the owner from the authenticated session. The API is a modular monolith; do not split modules into services without measured operational need and an explicit architecture decision.

### Data trust and clinical presentation

- Preserve source, author/verification status, units, timestamps and provenance when displaying health data.
- Separate user-entered, device-measured, imported and clinician-authored information. Do not visually imply equivalent clinical trust.
- Medicine alternatives require verified ingredient-set, ingredient-amount, strength, dosage-form and route equivalence plus an activated, reviewed source. A barcode match is catalog identification, not prescribing guidance.
- Empty or unavailable data stays empty/unavailable; never synthesize values, diagnosis, trends or clinical recommendations to fill a screen.
- Reminders are scheduling aids, not a substitute for clinician instructions. Notifications respect user preferences and Android notification permission.

### Local development topology

- PostgreSQL is the authoritative backend database; SQLite is not an approved server database.
- The API binds to loopback for local development. Android physical-device testing uses SSH local forwarding to the API loopback port; the debug URL is configurable and is not a production URL.
- The admin Next.js app proxies `/api/backend/*` to the configured local API listener. Confirm the current `next.config.mjs`, process and port before relying on a development port; never infer production topology from a local proxy setting.
- Development OTP and demo-agent access are strictly gated by `APP_ENV=development`. Release variants must not contain development-only hints or cleartext-network exceptions.

### Status and non-goals

- Android, backend and admin portal are active development surfaces with implemented foundations; they are not a certified medical device or a production healthcare deployment.
- Production SMS, regulatory/clinical validation, provider workflows, full FHIR exchange, consent-based external sharing, secure document storage, backup/restore rehearsal and production operational readiness remain separate acceptance gates unless explicitly marked complete in their owning roadmap documents.
- No AI diagnosis, prescribing, medication/dose changes or automatic disclosure of health data to AI providers is in scope by default.


### Local persistence implementation status

- The backend PostgreSQL database is the authoritative store for authenticated patient-care records. The Android app currently uses encrypted Android Keystore-backed storage for the session token and local preferences for settings.
- Room is an intended local database direction, but Room is not currently wired into the Android app dependencies or repositories. Do not claim offline clinical-record caching or encrypted Room storage is implemented until it is added, tested and documented.
- Offline-first record caching, conflict resolution, sync outbox/inbox and recovery behavior remain explicit engineering work; network-backed screens must present offline/error states honestly.


## Service illustrations and medication experience — 2026-12-02

- The service-information modal includes a service-specific vector illustration, title and localized description. Illustrations use restrained service accents on neutral surfaces and do not replace real clinical data.
- Medication creation uses one name field with an inline barcode scanner action. Development catalog autocomplete starts after three characters; unmatched names remain valid manual entries. The catalog lookup remains debug-only and must not be treated as a production dependency.
- Medication records can include a device-local photo selected through Android Photo Picker. The photo is encrypted with AES-GCM under a device-bound Android Keystore key, stored in noBackupFilesDir, and decrypted only for the medication card. It is not uploaded to the care API or copied into reminder notifications.
- Medication reminders use a local WorkManager daily schedule at the next selected local time, subject to Android notification permission and user notification settings. Reminders are prompts only and do not modify prescriptions.
- Medication cards display dose, frequency, next reminder and a local daily taken/not-yet-marked state. Adherence markers are device-local and are not represented as clinician-verified data.
- The care-provider directory uses synthetic, explicitly labeled demo profiles until a provider API and booking workflow are approved.


## Local-first product contract — 2026-12-05

This section supersedes earlier Android product notes that described PostgreSQL as the default source of truth for a patient's personal health record.

- First launch opens local profile creation. A phone number, OTP, Momken account or internet connection is not required to create or use the personal health record.
- The Android device is the default owner and source of truth for personal profile fields, medical-record metadata, measurements, medications, appointments/drafts, reminders, activity summaries and journal entries.
- Health data is stored in app-private, non-cloud-backed storage and encrypted with AES-GCM using a non-exportable Android Keystore key. Portable backups use a separate user-chosen passphrase and PBKDF2-HMAC-SHA256-derived AES-256-GCM key; the passphrase is not stored by the app.
- Saving or editing a health record never makes a network request. Account linking is optional and does not grant permission to upload health data.
- Cloud sync is off by default. Any future sync operation must require current, versioned, revocable consent with explicit data scopes, purpose and recipient. A login session or Android Health Connect permission is not consent to Momken cloud sync.
- Revoking consent prevents future uploads. It must not delete the local vault. Remote-copy deletion is a separate, clearly described action.
- Cloud provider search, appointment booking and other remote services may require an optional account and connectivity, but they must not silently upload the user's local health history.
- No health record is silently merged or overwritten. Sync conflicts require a reviewable resolution, retaining provenance and timestamps.
- Local clinical workflows must remain usable in airplane mode. UI must distinguish a local draft from a confirmed remote appointment or clinician-verified record.

### Implementation status

- Implemented: encrypted Android Keystore-backed atomic health vault; local-first first-run profile and local profile save; local medical-record create/update/delete; local care items, medications, appointments/drafts, reminders, measurements, goal progress and journal; local activity timeline; encrypted document and medication-photo import with AES-GCM in noBackupFilesDir; local attachment metadata and delete; optional account linking without automatic profile/record fetch or upload; explicit provider lookup/booking actions; versioned scope-based consent policy; Health Connect background upload gated by both current local consent and the separate remote consent; portable encrypted backup envelope (versioned format, PBKDF2-HMAC-SHA256 with 210,000 iterations, AES-256-GCM, random salt/nonce, authenticated metadata, per-attachment SHA-256); Settings UI for SAF export/import, passphrase entry and explicit replace confirmation; restore validates the complete snapshot and all attachment bytes before staging local encrypted files; a durable AtomicFile journal records the staged/rollback directory names and target snapshot SHA-256, and startup recovery reconciles the directory swap against the committed vault snapshot hash, preserving journal and recovery files when the state is ambiguous.
- Backend source implemented (not yet rolled into the running DEV API binary): authenticated patient-only encrypted snapshot routes; per-scope server consent grant/revoke with purpose and policy version; ciphertext-only payload storage; SHA-256 validation; per-scope revision checks and 409 conflicts; idempotency-key replay protection; explicit remote snapshot deletion separate from consent revocation; PostgreSQL migration 000018 applied and verified on the DEV database. The server treats the authenticated account as the recipient and does not accept a client-selected recipient ID. The encrypted payload remains opaque to the API.
- Automated verification on 2026-12-05: Android testDebugUnitTest passed after restore-recovery integration (150 tests, 35 suites, 0 failures/errors/skips); encrypted-backup coverage includes snapshot and attachment round-trip, wrong passphrase, tampering, unsupported version, empty passphrase, attachment metadata mismatch and corrupted attachment digest; restore-recovery policy tests cover committed-new, rollback-old, pre-swap preservation, and unreadable-vault fail-closed cases; backend go test ./... -count=1 passed across all packages; the same suite also passed with DATABASE_URL explicitly constrained to the Momken Health DEV PostgreSQL container, including the encrypted-sync SQL lifecycle integration test; git diff --check passed. These results do not prove physical-device or network-isolation behavior.
- Still open acceptance gates: recovery UX for a lost backup passphrase (the app cannot recover it); physical process-kill testing of every restore crash window; Android manual-sync client workflow (scope-specific encrypted payload generation, local encrypted outbox, consent/purpose UI, recipient display, preview, retry, remote restore and conflict-resolution UX); deployment of the new backend API binary to DEV and HTTP end-to-end verification; end-to-end network inspection proving no health requests on local profile/record edits; Android device instrumentation and airplane-mode tests; document preview/export; accessibility and full bilingual UI verification.
- No APK was built or installed. No production deployment, commit or push was performed.
- Do not mark the product Local-First complete until all items above have tests and the Android UI is verified on a physical device.
