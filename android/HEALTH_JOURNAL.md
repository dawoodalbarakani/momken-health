# Health Journal and Mood & Energy

## Scope
The Health Journal extends the existing patient activity area rather than introducing a second navigation destination. It contains patient-authored journal entries and the existing system activity timeline.

## Entry model
- Categories: `mood`, `medical`, `lifestyle`, `personal`.
- Title: 1–120 characters; note: up to 2,000 characters.
- Optional occurrence timestamp; server defaults to current UTC time.
- Explicit per-entry `is_private` flag.
- Mood entries require self-reported mood and energy scores, each 1–5. These are reflective check-ins, not diagnoses or clinical assessments.

## Privacy and tenancy
- All operations require an authenticated patient session and scope SQL queries to that patient ID.
- The mobile UI defaults new entries to private.
- Private entries remain visible to their owner but are excluded from the shared activity timeline.
- Non-private entries may create a title-only activity event. Notes and mood/energy scores are not copied into that timeline.
- No background synchronization or family sharing is enabled by this feature.

## API
- `GET /v1/patient/journal` — list the authenticated patient's entries.
- `POST /v1/patient/journal` — create a validated journal entry.
- `DELETE /v1/patient/journal/{id}` — delete an entry owned by the authenticated patient.

Database migration: `000016_patient_journal_entries`.

## Verification still required
Apply migration only after confirming the Development database target; run Android unit tests/build; then verify create/list/delete and private/public timeline behavior against Development. Do not apply this migration to Production as part of this work.
