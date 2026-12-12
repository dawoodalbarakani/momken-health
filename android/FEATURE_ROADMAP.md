# Momken Health Android — Feature Roadmap

## Product rules
- Android-first, Kotlin + Jetpack Compose + Material 3.
- Arabic RTL and English LTR; preserve accessible touch targets and dark theme.
- PostgreSQL remains the source of truth through the Go API; no SQLite.
- Never invent clinical records, diagnoses, medication advice, appointments, providers, or device readings.
- Health-data sharing requires explicit, revocable consent and least-privilege access.
- Offline edits must be queued and visibly marked until server acknowledgement; conflict resolution must not silently overwrite clinical data.

## Delivery phases

| Phase | Scope | Status |
|---|---|---|
| 1. Health planner | Today/upcoming schedule, appointments, reminders, medication overview, quick actions | In progress — integrated planner screen, live appointment/reminder/medication data, today/week/month/upcoming/all filters, and tap-through management of appointments/reminders added |
| 2. Medical record | Conditions, allergies, vaccinations, labs, imaging, procedures, documents, provenance and attachments | In progress — patient records are loaded from the authenticated API, searchable by title/type/facility/clinician/date/summary, and grouped by month with invalid dates clearly separated; record API is read-only and currently exposes summary metadata only |
| 3. Wellness | Activity, sleep, nutrition, hydration, goals, trends and supported health data sources | In progress — personal wellness goals and timestamped progress history persist through PostgreSQL API; Android records manual readings and plots up to 30 recent entries; Health Connect read-only access is implemented for daily steps and the last 7 days of sleep sessions; optional account sync now has separate server consent, manual upload, deduplicated storage, server-side record listing and revoke-and-delete behavior; richer aggregate source attribution and native-device verification remain pending |
| 4. Care coordination | Providers, family/caregiver access, insurance, emergency card, consent management | Planned — requires explicit consent and backend authorization contracts |
| 5. Offline-first | Encrypted local cache, pending-write queue, retry/backoff, sync status and conflict review | Planned — no SQLite; use an encrypted file cache and OS-protected key storage; SQLite is excluded |
| 6. Quality and release | Accessibility, localization, resilience, performance, security review, device testing and arm64 release | Planned |

## Current API-backed mobile capabilities
- `appointments`: list/create/update/delete.
- `medications`: list/create/update/delete.
- `measurements`: list/create/update/delete.
- `reminders`: list/create/update/delete, with local notification scheduling.
- `goals`: list/create/update/delete for patient-owned personal wellness goals; initial values and later progress readings are stored in a separate timestamped history table, with a patient+goal ownership constraint. Android supports recording manual readings, history retrieval and a trend chart (latest 30 points). Goals are user-defined and are not medical recommendations.
- Health Connect reads steps and sleep only after Android permission grants. Upload is a separate, optional Momken account consent and requires the user to tap Sync; no background upload is performed. Server records are patient-scoped, idempotently upserted, and listed back to the app. Revoking Momken consent deletes the server copies while retaining the consent-revocation timestamp; Android Health Connect permissions remain separately controlled in system settings.
- Goal progress sources are schema-labelled (`manual`, `android_health_connect`, `provider_import`); only manual writes are currently accepted by the patient API until authenticated device/provider ingestion is implemented.
- Patient profile, medical record list, dashboard summary, activity timeline and drug catalog are implemented in separate app flows.
- Medical records are sorted newest-first and grouped by localized month headings; records with invalid dates are retained in a clearly labelled unknown-date group.
- Detailed lab values, imaging files and document attachments are not presented as available until the API exposes them.

## Planner implementation notes
- Planner reads appointments, reminders and medications from the authenticated patient API.
- Scheduled timeline includes only active appointments with `starts_at` and active reminders with `due_at`.
- Calendar filters cover today, current week (Monday–Sunday), current month, upcoming and all active scheduled entries.
- Medication records are shown as an active medication overview; `created_at` is not misrepresented as a dose time.
- Appointment/reminder creation and timeline cards route to the existing API-backed management screens, where records can be created, edited and deleted.
- No booking confirmation or medication schedule is inferred where the backend has no corresponding data.

## Completion criteria for every phase
1. API contract and authorization are verified before UI wiring.
2. Domain logic has unit tests; API boundaries have integration tests.
3. Loading, empty, error, offline and permission-denied states are implemented.
4. Arabic and English layouts are checked, including RTL behavior.
5. Sensitive data is not logged; consent and audit requirements are enforced server-side.
6. Native device testing is completed before release claims are made.
