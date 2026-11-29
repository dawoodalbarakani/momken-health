# Architecture Overview

## System shape
Start with a modular monolith for the backend. Keep module APIs and ownership explicit so modules can be extracted later only when operational evidence justifies it.

## Components
- Android application: presentation, domain/use cases, repositories, encrypted local persistence and sync orchestration.
- Go API: authentication/session boundary, authorization, domain modules, REST handlers and OpenAPI contract.
- PostgreSQL: authoritative server-side relational store.
- Object storage: private medical documents with short-lived authorized access.
- Optional infrastructure: Redis for measured caching/coordination needs; push delivery provider for notifications. Neither is required for the first local foundation.
- Future provider portal and FHIR exchange gateway are separate delivery phases.

## Backend module boundaries
Identity & sessions; patient profile; medical history; medications; vitals; activity; sleep; documents; appointments; consent & sharing; notifications; audit; platform administration.

Each module owns its domain rules and persistence access. Cross-module operations use explicit application interfaces, not direct access to another module's tables.

## Android layers
- UI: Compose screens and reusable design components.
- Domain: use cases and domain models.
- Data: repositories, API clients and local data sources.
- Core: common, design system, database, network, security and testing.

## Data and sync
- PostgreSQL is the server system of record.
- Android local persistence uses Room, with encryption and keys protected by Android Keystore.
- Use an outbox/inbox approach, idempotency keys, versioned records and explicit conflict policies.
- Preserve source, captured time, received time, timezone and units for measurements.
- Do not silently overwrite clinician-authored data with device imports or stale offline edits.

## API and interoperability
- REST with OpenAPI 3.1 for application APIs.
- FHIR R4 mapping at the interoperability boundary; do not force the internal domain model to mirror every FHIR resource.
- All exchange operations require authorization, patient matching and consent evaluation.

## Security boundaries
- TLS for network traffic and encryption at rest.
- Independent identity/session service boundary.
- Server-side patient ownership, role and consent enforcement.
- Append-only access audit events.
- Private object storage and short-lived document access.
- No sensitive data in logs, analytics or notification previews.

## Deployment
Support cloud, on-premise and hybrid deployments through configuration and documented operational profiles. No production environment is provisioned by this foundation task.
