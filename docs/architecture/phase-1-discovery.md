# Phase 1 — System Discovery & Architecture

**Status:** Discovery baseline; decisions in the linked ADRs are proposals pending review.  
**Repository:** `dawoodalbarakani/momken-health`  
**Discovery baseline:** `a82fb864b18bcdc0ab2f65ff55aa81d56934a7e5`  
**Work branch:** `docs/phase-1-architecture-discovery`

## 1. Purpose and scope

This document records the observed system, establishes architectural boundaries, identifies material gaps, and defines verifiable implementation slices. It does not authorize production deployment, destructive data operations, or changes to the independent Admin worktree.

The repository was inspected at the baseline commit above. The inventory contains 4,098 tree entries. The observed stack is a Go modular monolith, PostgreSQL migrations, an Android Kotlin/Jetpack Compose client, and a Next.js administrative application. The Marketing application is a separate frontend surface.

## 2. Current system context

### Clients and external boundaries

- **Android patient application:** primary patient-facing mobile client; Kotlin, Jetpack Compose, Material 3, minSdk 26, ARM64-only APK configuration.
- **Admin portal:** Next.js 16 / React 19 / TypeScript. Its repository/worktree boundary must be established before any modification.
- **Marketing site:** React/Vite application with its own build and test commands.
- **Health Connect:** Android health-data integration. Server-side records and consent are represented separately from encrypted Sync Vault snapshots.
- **External provider / FHIR integrations:** not treated as implemented capabilities unless a concrete adapter and contract are verified.

### Backend deployment unit

The backend is currently organized as a Go modular monolith. Keep a single deployable unit while enforcing module ownership and explicit interfaces. Do not introduce service boundaries, queues, or distributed infrastructure without measured operational or domain reasons.

## 3. Domain boundaries

The following are logical bounded contexts, not a claim that every context is already independently deployable.

| Context | Responsibility | Primary data ownership |
|---|---|---|
| Identity & Sessions | OTP, session lifecycle, authentication and authorization context | users, sessions, OTP/session records |
| Patient Record | Patient profile, medical records, measurements and health history | patient-owned health records |
| Care Management | Medication plans, reminders, care plans and goals | patient care data |
| Activity & Health Connect | Activity and sleep imports, source attribution and provider consent | imported activity records |
| Journal | Private patient journal entries | journal entries |
| Drug Catalog | Drug reference data and controlled administration workflows | drug catalogue and import metadata |
| Appointments & Providers | Provider profiles, availability, bookings and booking lifecycle | provider and appointment records |
| Sync Vault | Encrypted snapshots, revisions, idempotency and sync consent | encrypted snapshot metadata and payloads |
| Consent & Privacy | Policy versions, purposes, grants, revocations and data-subject actions | consent evidence and policy versions |
| Audit & Platform Administration | Administrative actions, security events and operational controls | append-only audit events |

### Boundary invariants

1. A patient identifier is derived from the authenticated principal, never trusted from a client-supplied body or query parameter.
2. Every patient-owned read, write, export and delete operation is scoped to that principal and authorized purpose.
3. Provider access is a separate authorization relationship; a provider profile is not itself permission to read a patient's record.
4. Sync Vault ciphertext is opaque to the server. The server may validate envelope metadata, digest, revision, consent and size, but must not claim to inspect encrypted clinical content.
5. Health Connect imports and Sync Vault backups are distinct data products with separate consent and retention semantics.
6. Administrative/demo identities must not bypass production authorization or access real patient data by default.
7. Audit records must not contain raw OTPs, bearer tokens, plaintext clinical payloads, or encryption keys.

## 4. Data and persistence architecture

### Current observed state

- PostgreSQL is the backend's central relational database; the repository contains 19 up migrations at the inspected baseline.
- Android currently implements a local encrypted file vault. The inspected implementation uses AES/GCM/NoPadding, an Android Keystore-held key, and AtomicFile-backed persistence. It serializes a versioned JSON snapshot and includes a sync outbox.
- This is not a Room-backed persistence implementation at the inspected baseline. Documentation and future design must not describe Room as active until the code actually uses it.
- Sync Vault stores encrypted snapshot payloads and uses scope, revision, idempotency and consent checks.
- Health Connect imported records are persisted in a separate patient-scoped table.

### Data classification

| Class | Examples | Minimum handling |
|---|---|---|
| Authentication secrets | OTPs, session credentials | one-way hashing where applicable, short lifetime, never log |
| Direct identifiers | name, date of birth, contact details | least privilege, access audit, retention policy |
| Clinical records | diagnoses, labs, prescriptions, measurements | patient-scoped authorization, encryption in transit/at rest, export/delete controls |
| Sensitive journal | private notes and mood/energy entries | private by default, explicit sharing only |
| Sync ciphertext | encrypted snapshots and outbox envelopes | opaque server storage, integrity/revision checks, explicit consent |
| Operational metadata | request IDs, timestamps, error codes | minimize identifiers and payload detail; retention schedule |
| Audit evidence | actor, action, resource reference, outcome | append-only controls, no secrets or plaintext clinical content |

### Data lifecycle requirements

Every sensitive data class must define: owner, source/provenance, lawful/product purpose, collection basis, retention period, export behavior, deletion behavior, backup expiry, and audit requirements. Do not infer a retention period where no policy has been approved.

## 5. Identity, authorization and consent

Authentication proves identity; authorization decides what the principal may do; consent records a patient's choice for a defined purpose. These are separate controls.

Required authorization layers:

1. Authenticate the principal and establish immutable server-side identity context.
2. Resolve role and resource relationship for the requested action.
3. Enforce patient ownership or an explicitly granted provider/caregiver relationship.
4. Check purpose-specific consent where required.
5. Apply data-class restrictions and audit the sensitive action.
6. Deny by default when relationship, policy version, or consent state is unknown.

Consent must be granular by data scope and purpose, versioned, timestamped, attributable to the patient, revocable, and inspectable. A consent grant is not a blanket authorization for unrelated processing.

### Known lifecycle distinction

The inspected Health Connect revocation path deletes imported Health Connect records. The Sync Vault tests explicitly exercise revocation without deleting the encrypted snapshot. This is a material product/privacy policy distinction, not necessarily a code defect: the product must decide whether revocation means stop future access/sync, delete active server copies, schedule expiry, or some combination. Until approved, do not silently reinterpret the current behavior.

## 6. Offline-first and synchronization

Android's local vault and sync outbox establish an offline-capable direction. The architecture must specify the full state machine before expanding synchronization:

- Local mutation and durable outbox write are atomic from the user's perspective.
- Each operation carries an idempotency key, scope, expected revision, policy version and integrity digest.
- Server authorization and active consent are checked at execution time, not only when the outbox item was created.
- Revision conflicts are explicit; the client must not silently overwrite a newer server revision.
- Retryable transport failures retain the outbox item; permanent validation, authorization or consent failures become actionable blocked states.
- Revoke, logout, account switch, key invalidation, app reinstall and restore each have defined local-vault behavior.
- A sync acknowledgement is persisted before an outbox item is removed.
- Clock skew and duplicate delivery must not create duplicate clinical records.

Conflict policy is domain-specific. Do not use last-write-wins for clinical records without a field-level safety analysis. Prefer immutable event/record identity and explicit reconciliation for conflicting edits.

## 7. API contracts and versioning

Only `contracts/openapi/auth.yaml` was present in the contracts inventory at this baseline. Extend a contract-first API surface for all externally consumed routes.

Required contract groups:

- Identity and session lifecycle
- Patient profile and health record
- Care plans, medications, reminders and goals
- Journal
- Activity and Health Connect
- Sync Vault and consent
- Providers and appointments
- Administrative operations

Contract requirements:

- OpenAPI 3.x with stable operation IDs, request/response schemas, error envelopes and security declarations.
- Explicit pagination, filtering, sorting and timestamp conventions.
- Explicit idempotency semantics for retryable writes.
- No patient ID accepted as an authority-bearing field when it can be derived from the authenticated principal.
- Backward compatibility policy and deprecation windows for mobile clients.
- Contract validation in CI and tests for authorization/error behavior.
- Redacted examples only; no real patient data in fixtures.

## 8. Documents and attachments

The Android local model contains attachment metadata. A complete private document service is not established by that fact alone. Before introducing cloud attachment storage, define:

- private object storage and opaque object keys;
- upload authorization, content length/type limits and malware scanning;
- encryption and key ownership;
- short-lived download authorization;
- patient/provider access checks at every retrieval;
- retention, legal hold if applicable, deletion and backup expiry;
- audit events without logging file contents or sensitive filenames.

Do not expose public object URLs for medical documents.

## 9. Security and privacy threat areas

| Threat | Required control / verification |
|---|---|
| Cross-patient IDOR | server-derived identity; negative tests for every patient resource |
| Token theft / browser XSS | review Admin bearer token in sessionStorage; assess BFF/HttpOnly secure cookie design |
| Consent race | transactional consent check with sync write; tests for revoke-vs-upload concurrency |
| Stale encrypted snapshots | documented retention and delete semantics after revocation |
| Android key loss | explicit recovery/restore UX; never silently replace an inaccessible key |
| Replay / duplicate writes | idempotency constraints and retry tests |
| Provider overreach | explicit patient-provider relationship and purpose-scoped grants |
| Demo privilege leakage | isolated demo data and production deny-by-default policy |
| Sensitive logging | structured redaction tests and audit payload allowlist |
| Attachment exposure | private storage and per-request authorization |

This is a threat-area inventory, not a completed penetration test or formal compliance certification.

## 10. Observability and operations

- Correlate requests with opaque request IDs; do not put patient identifiers or clinical payloads in metric labels.
- Log authorization failures, consent changes, sync conflicts and administrative mutations with redacted context.
- Define SLOs only after baseline traffic and latency measurements.
- Health checks must distinguish liveness from dependency readiness.
- Database migrations must be forward-safe, reviewed and tested against a disposable database before release.
- Backups require tested restore procedures, encryption, access controls and expiry aligned with the approved retention policy.

## 11. Architecture decision register

| ADR | Topic | Status |
|---|---|---|
| ADR-001 | Go modular monolith | Proposed |
| ADR-002 | Android encrypted local vault | Proposed |
| ADR-003 | Consent, revocation and retention semantics | Open policy decision |
| ADR-004 | Contract-first API | Proposed |
| ADR-005 | Private medical document storage | Proposed |

See `docs/architecture/decisions/`.

## 12. Implementation slices and acceptance criteria

### Slice A — Authorization and ownership

- Inventory every route and required role/resource relationship.
- Add negative tests proving patient A cannot read or mutate patient B's resources.
- Prove provider and admin access requires explicit authorization.
- Verify demo identities cannot access production patient data.

### Slice B — Consent and data lifecycle

- Publish a scope/purpose matrix for Health Connect and Sync Vault.
- Decide revocation semantics separately for imported records and encrypted backups.
- Add transactional race tests for revoke concurrent with sync.
- Add export/delete/backup-expiry behavior and auditable evidence.

### Slice C — Offline sync correctness

- Document and test local outbox states and transitions.
- Test duplicate delivery, digest mismatch, stale revision, retry, key invalidation, logout and account switching.
- Ensure outbox deletion occurs only after durable acknowledgement.
- Define per-domain conflict resolution.

### Slice D — API contracts

- Add OpenAPI contracts for all active route groups.
- Validate route/schema drift in CI.
- Add compatibility tests for supported Android client versions.
- Standardize error envelopes, pagination and idempotency.

### Slice E — Documents and attachments

- Approve data classification and retention requirements.
- Implement private storage only after authorization, scanning, encryption and deletion design are reviewed.
- Test unauthorized download, expired URL, oversized file, invalid type and deletion.

### Slice F — Admin security and ownership boundary

- Inspect the independent Admin worktree/repository status before changing it.
- Resolve the npm/pnpm lockfile and test-command documentation mismatch in that repository only.
- Review token storage and role-specific administrative routes.
- Establish CI ownership without folding an independent repository into root CI by assumption.

## 13. Definition of done for Phase 1

- [ ] Domain ownership and route-to-context map reviewed.
- [ ] Data inventory includes owner, provenance, purpose and lifecycle.
- [ ] Role/resource matrix covers patient, provider, caregiver and administrator.
- [ ] Consent matrix and revocation/retention policy approved.
- [ ] Offline sync state machine and conflict rules documented.
- [ ] OpenAPI coverage plan maps every active route.
- [ ] Attachment security and retention design approved.
- [ ] Threat model has owners and testable mitigations.
- [ ] ADR proposals are accepted, revised or explicitly deferred.
- [ ] Implementation slices have tests and acceptance criteria.
- [ ] No unsupported claim of regulatory certification or security testing.

## 14. Explicit non-goals

- No migration from modular monolith to microservices.
- No switch from PostgreSQL backend persistence based on this discovery.
- No claim that Room is currently used by Android.
- No cloud AI processing of patient data without a separately approved purpose, consent and security design.
- No production deployment, destructive data cleanup, or modification of the independent Admin worktree in this documentation phase.
