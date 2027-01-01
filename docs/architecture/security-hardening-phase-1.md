# Phase 1 Security Hardening — Admin Mutation Boundary

**Status:** Implemented on `fix/admin-audit-atomicity`; pending CI and review.  
**Scope:** Administrative mutation payload validation and audit transaction integrity.

## Verified route boundaries

- Patient-facing routes are gated by `patient`; the handlers use the authenticated user ID for patient-owned SQL operations.
- Clinician booking and availability routes are gated by `clinician` or `provider_admin`; the inspected appointment store scopes provider operations through the provider profile attached to the authenticated user.
- Administrative routes are gated by `platform_admin`, with a limited read-only `demo_agent` exception controlled by the development/production middleware.
- The existence of the `caregiver` role does not establish patient access; no caregiver-to-patient grant model is implemented in the inspected route inventory.

These are source-level findings, not a penetration-test certification.

## Findings addressed

1. Several admin JSON decoders accepted unknown fields or silently ignored trailing JSON values. Role assignment, user status, source approval and drug-import submission now use strict decoding.
2. User status updates previously committed before writing the audit event, and ignored audit insertion errors. The status change and audit event now share one transaction; audit failure rolls the status change back.
3. Drug import rejection and source activation had the same non-atomic audit behavior. Both now update and audit within one transaction.
4. UUID paths are accepted by PostgreSQL case-insensitively. The self-role-change guard now compares UUID text case-insensitively, matching database semantics.

## Regression coverage

- Strict role payload tests: unknown fields, second JSON object and trailing non-JSON data.
- Strict user-status payload tests: unsupported status, unknown fields and trailing data.
- Strict source-approval and import-submission payload tests.
- PostgreSQL integration test verifies user status and audit event commit together, then installs a test trigger that forces audit insertion to fail and verifies the status update rolls back.

## Remaining security work

- Cross-patient and cross-provider negative integration cases should cover each resource family, not only representative handlers.
- Audit storage is not yet database-enforced append-only. No retention period or tamper-evident external sink is selected.
- Admin session token storage in the web worktree remains a separate browser-security review; replacing sessionStorage with a BFF/HttpOnly cookie requires coordinated frontend/backend deployment design.
- Caregiver grants, provider-admin cross-provider scope, and patient-to-provider information visibility remain policy decisions. No access is inferred from role names.
- The current API contract file documents the four hardened admin mutation endpoints; read-only admin endpoints and remaining routes still need a complete contract inventory.

## Operational safeguards

No production deployment, database data mutation, PR merge, or `main` update is part of this change.
