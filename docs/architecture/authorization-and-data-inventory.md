# Authorization and Data Inventory

**Status:** Source-code and migration inventory; not a security certification.  
**Repository:** `dawoodalbarakani/momken-health`  
**Code baseline inspected:** `a82fb864b18bcdc0ab2f65ff55aa81d56934a7e5`  
**Documentation branch:** `docs/phase-1-architecture-discovery`

This document records observed route gates, identity propagation, resource ownership, and database entities. It distinguishes verified implementation from policy decisions and areas requiring additional tests.

## 1. Authorization model observed

Authentication is implemented by `identity.RequireSession`: it validates a bearer token against a non-revoked, unexpired session for an active user, then loads that user's roles into request context. `identity.RequireRoles` checks only whether the principal has one of the supplied roles. It is a route-level gate, not proof that the principal owns a resource addressed by a path ID.

Patient handlers that were inspected generally obtain the patient/user ID from `identity.UserFromContext`, then pass that ID to their stores. The corresponding SQL must still scope every read and mutation to that ID. The evidence and remaining verification items are listed below.

### Role inventory

The database role constraint permits:

| Role | Observed route access | Important boundary |
|---|---|---|
| `patient` | Patient routes, drug catalogue reads, provider directory and patient bookings | Patient routes are scoped to the authenticated user where verified below. |
| `clinician` | Clinician profile, availability and booking routes | The role does not grant patient-record access. |
| `provider_admin` | Same clinician route gate as `clinician` | No separate provider-admin scope or cross-provider authority is established by the inspected router/store code. |
| `platform_admin` | `/v1/admin/*` | Administrative access; individual handler actions and audit behavior still require review. |
| `demo_agent` | Admin GET routes in development; only GET `/v1/admin/overview` outside development | Development GET access is broader than the production overview exception. Some demo-specific queries filter seeded users/patients, but not every admin GET query is demo-scoped. |
| `caregiver` | Role exists in the database | No caregiver-to-patient relationship table or caregiver patient-data route was found in the inspected migrations/router. Do not infer access from the role's existence. |

## 2. Route-to-role and resource-scope matrix

The router is registered in `backend/cmd/api/main.go`. Handler and SQL evidence is summarized here; routes sharing a handler are grouped.

| Route group | Methods / operations observed | Router gate | Identity and resource scope |
|---|---|---|---|
| `/health/*` | Health/readiness endpoints (handler methods not audited here) | None | Operational health only; no patient identity is supplied by the router. |
| `/v1/auth/*` | POST demo-agent session, OTP request, OTP verify | Public | Authentication endpoints; no existing session required. Demo-agent availability is controlled by the auth service/configuration. |
| `/v1/auth/logout` | POST session revocation | Bearer token parsed by logout handler; no `RequireSession` wrapper | The token is hashed and passed to session revocation. |
| `/v1/me` | Authenticated identity response | `RequireSession` | Returns the current user's ID and roles from context. No role-specific gate. |
| `/v1/patient/profile` | GET, PUT | Session + `patient` | Handler derives ID from context; profile SQL uses `patient_profiles.user_id=$1`. PUT does not accept a caller-supplied user ID. |
| `/v1/patient/dashboard`, `/v1/patient/records` | Health-data reads | Session + `patient` | Handler receives authenticated user context; inspected SQL filters by the authenticated ID. |
| `/v1/patient/activity` | GET activity timeline | Session + `patient` | Handler passes context user ID; SQL filters `patient_activity_events.patient_id=$1`. |
| `/v1/patient/journal`, `/v1/patient/journal/{id}` | GET list, POST create, DELETE entry | Session + `patient` | Handler passes context user ID; list and delete SQL filter by `patient_id`; create sets `patient_id` from context. |
| `/v1/patient/sync/{scope}` | GET, PUT, DELETE encrypted snapshot | Session + `patient` | Handler derives user ID from context and restricts scope to a fixed allowlist. Store queries key by `user_id + scope`. GET/PUT require active consent for the current policy version. Snapshot DELETE uses expected revision and does not require active consent. |
| `/v1/patient/sync/{scope}/consent` | POST grant, DELETE revoke | Session + `patient` | Consent is keyed by authenticated user and scope. Revocation does not delete the encrypted snapshot. |
| `/v1/patient/health-connect` | GET status/records, POST/DELETE consent, POST sync | Session + `patient` | Handler passes context user ID to all store methods. Sync requires active consent. Revoke updates consent and deletes imported Health Connect records in one transaction. The records GET query itself does not check consent; after a successful revoke the current implementation has deleted those rows. |
| `/v1/drugs/*` | GET catalogue search, barcode lookup and alternatives | Session + `patient` | Data is shared drug-reference catalogue metadata, not a patient-specific prescription or medication record. The handler itself has no role check; authorization currently comes from router middleware. |
| `/v1/patient/providers/*`, `/v1/patient/bookings/*` | GET provider directory/slots, GET/POST bookings, PATCH patient booking status | Session + `patient` | Booking list/create/transition pass context user ID. Store SQL filters patient booking reads and transitions by patient ID. Provider/slot discovery is directory data, not patient-owned data. |
| `/v1/clinician/profile`, `/v1/clinician/availability/*`, `/v1/clinician/bookings/*` | GET/PUT profile, GET/POST availability, block/update slots, GET/PATCH bookings | Session + `clinician` or `provider_admin` | Store SQL scopes provider operations through `provider_profiles.user_id=$1` and clinician booking queries/transitions through the provider profile. No patient-record access is established. |
| `/v1/patient/appointments`, `medications`, `measurements`, `reminders`, `goals` | Care-item CRUD and goal progress operations | Session + `patient` | Handler passes context user ID; SQL list/update/delete predicates use patient ID. Goal progress uses a composite FK tying `goal_id` to the same `patient_id`. |
| `/v1/admin/*` | Admin overview, user/patient/audit reads and drug-source/import administration | Session + `platform_admin`, or development/production demo rules described above | Demo queries have selective seeded-data filters; do not assume all development demo GET endpoints are synthetic-only. |

## 3. Data ownership inventory from migrations

The inventory below covers all tables created or changed by migrations 000001–000019 at the inspected baseline.

### Identity and authentication

| Table | Ownership / key relationship | Data classification |
|---|---|---|
| `users` | Root account; UUID identity | Direct identifier (E.164 phone), account status and timestamps |
| `otp_challenges` | Phone-keyed challenge; no user FK | Phone number, code hash, attempts, expiry and consumption state |
| `sessions` | `user_id → users.id ON DELETE CASCADE` | Token hash, expiry and revocation state |
| `user_roles` | `user_id → users.id ON DELETE CASCADE`; PK `(user_id, role)` | Authorization assignments and grant timestamp |

### Patient-owned data

| Table | Owner key | Data classification / notes |
|---|---|---|
| `patient_profiles` | `user_id` PK/FK to users | Identity and profile details, date of birth, body measurements, emergency contacts, allergies and conditions |
| `medical_records` | `patient_id → users.id` | Clinical record title/type, facility, clinician, date and summary |
| `health_measurements` | `patient_id → users.id` | Typed health metrics, values, units, source and measurement time |
| `patient_care_items` | `patient_id → users.id` | Care plans/items, medications, reminders, appointments, measurements and goals; JSONB payload |
| `patient_goal_progress` | `patient_id → users.id`; composite FK `(goal_id, patient_id)` to care item | Goal progress values, units, notes, source and timestamps |
| `patient_activity_events` | `patient_id → users.id` | Activity summaries and JSONB metadata; includes trigger-generated care/profile activity |
| `patient_health_connect_consents` | `patient_id` PK/FK to users | Health Connect enabled/revoked timestamps |
| `patient_health_connect_records` | `patient_id → users.id` | Typed imported steps/sleep records; unique `(patient_id, record_id)` |
| `patient_journal_entries` | `patient_id → users.id` | Mood, medical, lifestyle and personal notes; privacy flag and optional scores |

### Sync Vault

| Table | Owner key | Data classification / notes |
|---|---|---|
| `patient_sync_consents` | `user_id → users.id`; PK `(user_id, scope)` | Purpose- and policy-version-specific grant/revocation state |
| `patient_encrypted_sync_snapshots` | `user_id → users.id`; PK `(user_id, scope)` | Opaque encrypted BYTEA payload, digest, revision, purpose and update time |
| `patient_sync_idempotency` | `user_id → users.id`; PK `(user_id, scope, idempotency_key)` | Commit/idempotency metadata, digest, purpose, revision and commit time; no snapshot payload |

Migration 000019 expands Sync Vault scopes to include `profile`, `medical_records`, `medications`, `appointments`, `measurements`, `reminders`, `care_plans`, `journal` and `activity`.

### Provider and appointment data

| Table | Owner key | Data classification / notes |
|---|---|---|
| `provider_profiles` | `user_id → users.id`, unique | Provider profile, specialty, facility, location, visit modes and publication state |
| `provider_slots` | `provider_id → provider_profiles.id` | Provider-owned availability windows and status |
| `appointment_bookings` | `patient_id → users.id`; `provider_id` and `slot_id` reference provider data | Patient/provider/slot relationship, visit details, notes and booking lifecycle |

### Shared drug-reference catalogue and governance

| Tables | Ownership / classification |
|---|---|
| `drug_ingredients`, `drug_manufacturers`, `drug_products`, `drug_product_ingredients`, `drug_packages`, `drug_country_availability`, `drug_interactions` | Shared curated reference catalogue; not owned by a patient. Contains bilingual drug/product information, composition, package/barcode, country availability, interaction references and warnings. |
| `drug_reference_sources` | Shared source registry with trust level, active/review status and provenance. `reviewed_by` is a user reference, not resource ownership. |
| `drug_import_batches` | Shared catalogue ingestion/review workflow. `created_by` and `reviewed_by` identify operators, not patients; payload contains imported catalogue data. |

### Audit

| Table | Ownership / classification |
|---|---|
| `audit_events` | Shared audit evidence with nullable `actor_id`, action, resource type/id, request ID and timestamp. `actor_id` is not declared as a foreign key. The migration defines the table and timestamp index but does not itself enforce append-only behavior or a retention schedule. |

## 4. Lifecycle and deletion behavior observed

- Most patient-owned tables reference `users(id)` with `ON DELETE CASCADE`. This describes physical user deletion behavior, not a product-level retention policy.
- `users.status` permits `active`, `suspended` and `deleted`; setting status to `deleted` is not the same as executing physical deletion.
- Drug import batches and drug source review metadata reference users without an explicit cascade action. These references may prevent physical user deletion while referenced.
- `audit_events.actor_id` is not FK-linked to users, so audit evidence can remain after user deletion; no retention duration is specified.
- Health Connect consent revocation currently updates consent and deletes that patient's imported Health Connect rows in one transaction. The schema itself does not define a retention period.
- Sync Vault consent revocation blocks future GET/PUT operations that require active consent but leaves the encrypted snapshot intact. Snapshot deletion is a separate revision-checked operation. User deletion cascades to the consent, snapshot and idempotency rows.
- No medical document/object-storage table was found in migrations 000001–000019. Android attachment metadata alone does not establish server-side document storage.

## 5. Security and product-policy findings

These are source-backed findings, not a completed penetration test.

### 5.1 Journal privacy default — approved and implemented

The approved product policy is **private by default**. The API initializes omitted is_private to true; an entry is shared only when the patient explicitly sends is_private: false. The SQL store creates an activity timeline event only for explicitly shared entries.

Migration 000020 changes the database default to true, converts legacy false values to private because the old default makes explicit consent indistinguishable, and removes derived journal_entry activity events that contain journal titles. The migration down file reverts only the schema default; it intentionally does not restore legacy visibility or deleted timeline rows.

Regression tests cover omitted is_private and explicit false. The database migration integration test verifies the new column default. The Android feature inventory inspected for this change contains no journal creation client or journal screen; therefore no Android journal payload code was changed. When that feature is added, it must omit sharing by default and expose a deliberate opt-in.

### 5.2 Booking transitions are not actor-specific

The appointment store checks booking ownership for patient/provider operations, but the transition predicate is shared and receives no actor type. The same status transition matrix is available to either owner. For example, both the patient owner and provider owner can request transitions that are globally allowed from the current state.

**Required decision:** define which actor may confirm, reject, cancel or complete a booking, then enforce actor-specific transitions and tests. Do not rely on the router role alone for workflow authorization.

### 5.3 Provider-admin semantics are not distinct

The router permits both `clinician` and `provider_admin` on the same clinician endpoints. Store ownership is based on the provider profile attached to the authenticated user. No cross-provider administration rule is evident.

**Required decision:** either define provider_admin as self-scoped (same as clinician) or specify and implement an explicit administrative scope. Do not assume the role name grants access to other providers.

### 5.4 Caregiver role has no relationship model

The `caregiver` role is permitted by the database constraint, but no caregiver-patient relationship/grant table or caregiver patient-data route was found in the inspected migrations and router.

**Required decision:** define whether caregiver access is in scope. If so, model explicit patient-issued, purpose- and resource-scoped grants with revocation and audit; a role assignment alone must not grant access.

### 5.5 Health Connect read behavior after revocation

The records GET path does not check active consent in its read query. The current revoke transaction deletes imported records, so successful revocation currently removes the rows that this endpoint would return. If retention, export or delayed deletion semantics change, the read path must be aligned with the approved policy.

**Required verification:** add an integration test for revoke racing with sync and a post-revocation GET. Define whether an empty response or explicit forbidden response is the desired product contract.

### 5.6 Demo admin access in development

In development, `demo_agent` may perform GET requests across the admin handler, not only the overview route. Some user/patient/audit queries are filtered to seeded demo identities, but not all catalogue/source/import reads are similarly filtered.

**Required safeguard:** keep development demo data isolated from real patient data and add tests proving demo credentials cannot reach production admin routes. Avoid describing the development behavior as a production authorization bypass.

### 5.7 Audit immutability and actor references

The audit table permits nullable actor IDs and does not declare an actor FK or append-only constraint in its migration. This may be intentional for retention across account deletion, but database-level immutability and audit event completeness are not established by the schema.

**Required verification:** inspect write paths and database permissions/triggers; define how system/anonymous actors are represented and how audit retention is governed.

## 6. Phase 1 decisions still open

| Decision | Current evidence | Gate before implementation |
|---|---|---|
| Journal privacy default and activity visibility | Approved: private by default; explicit is_private: false only for sharing; migration 000020 protects legacy entries and removes derived journal timeline events | Implemented on fix/journal-private-by-default; pending CI and review |
| Sync Vault revoke vs delete/expiry | Revocation leaves snapshot; separate DELETE exists | Product/privacy approval and retention policy |
| Caregiver access | Role exists; relationship model/routes absent | Product scope and grant model |
| Provider-admin scope | Same router gate as clinician; self-scoped store operations | Product/authorization policy |
| Booking actor transitions | Shared state transition matrix | Product workflow policy |
| Health Connect post-revoke reads | Revocation deletes rows; GET has no consent predicate | Product contract and race tests |
| Audit retention/immutability | Table has actor/resource metadata; no schema-level append-only or retention rule | Security/operations policy |
| Physical account deletion | Patient data cascades; operator references may block deletion; audit actor is not FK-linked | Data lifecycle and legal/product policy |

## 7. Next implementation-ready outputs

1. Approve or revise the policy decisions in Section 6.
2. Convert the route matrix into table-driven authorization tests, including negative cross-patient and cross-provider cases.
3. Define actor-specific booking transitions.
4. Journal privacy policy is approved and implemented on fix/journal-private-by-default; verify CI and review before merge.
5. Add an explicit caregiver relationship model only if caregiver access is approved.
6. Complete data export, deletion, replica and backup-expiry semantics before implementing destructive lifecycle operations.
7. Expand OpenAPI contracts only after the active route inventory and authorization rules are stable.

## Decision update — Journal privacy

The journal privacy decision is approved: entries are private by default, and titles enter the activity timeline only after an explicit sharing choice. See ADR-006 and migration 000020. Historical rows created under the old implicit-public default are treated as private; their derived journal activity events are removed because the old schema cannot prove an explicit opt-in.
