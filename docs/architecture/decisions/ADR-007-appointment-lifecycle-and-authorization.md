# ADR-007: Appointment Lifecycle and Actor Authorization

- **Status:** Accepted — lifecycle and actor matrix approved on 2027-01-01; remaining policy details are explicitly open.
- **Date:** 2027-01-01
- **Scope:** Go appointments module, PostgreSQL appointment schema, patient and clinician API.
- **Depends on:** ADR-001 (modular monolith), ADR-004 (contract-first API), and the Phase 1 authorization baseline.

## Context

The current appointment marketplace is implemented in `backend/internal/appointments` and introduced by migration `000017_appointment_booking_marketplace`.

The current implementation provides:
- Published provider profiles and provider availability slots.
- Patient booking requests against an available slot.
- Provider booking inbox and status updates.
- Patient booking history and cancellation.
- PostgreSQL row locking while a slot is booked or a booking is transitioned.

This ADR records the observed behavior and proposes a safer lifecycle boundary. It does not silently decide cancellation deadlines, rescheduling policy, no-show grace periods, notifications, or administrative override policy.

## Observed implementation

### Existing booking states

The Go domain function `CanTransition` and migration 000017 currently recognize:

- `requested`
- `confirmed`
- `rejected`
- `cancelled`
- `completed`

The current transition graph is:

| From | To | Current behavior |
|---|---|---|
| requested | confirmed | Allowed |
| requested | rejected | Allowed |
| requested | cancelled | Allowed |
| confirmed | completed | Allowed |
| confirmed | cancelled | Allowed |
| rejected / cancelled / completed | any | Rejected |

The transition function is state-only: it does not receive the actor or enforce actor-specific permissions.

### Existing actor/API behavior

| Actor | Endpoint | Current capability |
|---|---|---|
| Patient | `POST /v1/patient/bookings` | Create a `requested` booking |
| Patient | `GET /v1/patient/bookings` | List own bookings |
| Patient | `PATCH /v1/patient/bookings/{id}/status` | Request `cancelled` only |
| Clinician | `GET /v1/clinician/bookings` | List bookings for own provider profile |
| Clinician | `PATCH /v1/clinician/bookings/{id}` | Request `confirmed`, `rejected`, `completed`, or `cancelled` |

The handler derives the patient/provider owner from the authenticated user passed to the store. The integration test wraps the handler with `RequireSession` and role middleware for `patient` and `clinician`. The handler itself checks for an authenticated identity and route namespace; it does not independently verify the role. Production route registration must therefore be included in the authorization verification before implementation changes.

### Existing slot behavior

- Creating a booking locks an `available` slot with `FOR UPDATE`, inserts a `requested` booking, and marks the slot `booked` in one transaction.
- A partial unique index permits only one active (`requested` or `confirmed`) booking per slot.
- Rejecting or cancelling a booking changes its slot from `booked` to `available` in the same transaction.
- Completing a booking leaves the slot `booked`, preserving the occupied time.
- Provider slot edits and blocking are restricted to `available` slots.

These are useful concurrency safeguards and should be preserved.

## Proposed lifecycle

Keep the initial booking lifecycle small and explicit:

| State | Meaning | Terminal |
|---|---|---|
| `requested` | Patient requested the slot; slot is reserved pending provider response | No |
| `confirmed` | Provider accepted the appointment | No |
| `rejected` | Provider declined the request | Yes |
| `cancelled` | Patient or provider cancelled before completion | Yes |
| `completed` | Provider recorded that the appointment took place | Yes |
| `no_show` | Provider recorded that the patient did not attend | Yes |

Proposed transitions:

| From | To | Actor | Preconditions |
|---|---|---|---|
| requested | confirmed | Owning provider | Booking belongs to provider; slot remains reserved |
| requested | rejected | Owning provider | Booking belongs to provider |
| requested | cancelled | Owning patient or owning provider | Cancellation policy permits it |
| confirmed | cancelled | Owning patient or owning provider | Cancellation policy permits it |
| confirmed | completed | Owning provider | Appointment end time has passed |
| confirmed | no_show | Owning provider | Appointment end plus an approved grace period has passed |

Terminal states must not be reopened by ordinary patient/provider actions. Any exceptional correction should be a separately authorized, audited administrative operation, not a normal transition.

This graph is a proposal, not an approved product policy. In particular, the cancellation preconditions and no-show timing require product approval before runtime enforcement.

## Actor authorization rules

1. **Patient ownership:** a patient may create bookings for their authenticated identity only. Patient list, read, cancel, and reschedule operations must be scoped to that same identity.
2. **Provider ownership:** a clinician may manage only bookings attached to the provider profile owned by their authenticated user. A provider profile ID supplied by a client must never grant access.
3. **Role and ownership are both required:** route middleware establishes the broad role; the domain/store operation must still enforce the resource owner. UI hiding and route names are not authorization controls.
4. **No implicit admin override:** the current appointment module has no separately specified platform-admin booking workflow. Do not grant one by implication.
5. **No provider-to-patient relationship is implied:** a booking grants only the access needed to manage that appointment. It must not become a general patient-record grant.
6. **Least disclosure:** provider booking views should receive only the patient/appointment fields needed for the booking workflow. Clinical records and private journal content are out of scope.

## Slot reservation invariants

- A slot can have at most one active booking.
- `requested` and `confirmed` both reserve the slot.
- `rejected` and `cancelled` release the slot atomically with the booking transition.
- `completed` and `no_show` retain the historical slot association; they must not make a past slot bookable again.
- Rescheduling must not be implemented as an uncoordinated pair of ordinary updates. It requires a single transaction that locks both the old booking/slot and the target slot, validates ownership and availability, then records the replacement and history atomically.
- The existing row locks and partial unique index should remain part of the concurrency boundary.

## Audit, idempotency, and notifications

The implementation records accepted transitions in the existing append-only audit table in the same transaction as the state change. The action records previous state, next state, and actor role; the actor user ID and booking ID are stored in their dedicated columns. No clinical note or free-text payload is copied.

Remaining requirements before broader production lifecycle expansion:

- Record each accepted transition as an append-only event with booking ID, actor user ID, actor role, previous state, new state, server timestamp, and a bounded reason code where policy requires one.
- Do not copy free-text clinical notes or sensitive clinical payloads into audit metadata.
- Persist the state change and audit event in the same database transaction.
- Add an idempotency strategy for booking creation and any retryable command that could otherwise create duplicate effects.
- Treat notifications as post-commit side effects. A failed notification must not roll back a valid booking transition; delivery retries must not repeat the state change.
- Do not introduce an external queue/provider until the delivery requirement and operational owner are approved.

## Concurrency and time handling

- Keep booking state transitions serialized by locking the booking row.
- Lock the relevant slot row when changing its reservation state; use a consistent lock order for operations involving both booking and slot.
- Re-check ownership, current state, and slot state inside the transaction, not only before it.
- Use UTC instants for persistence and preserve the provider/facility timezone as scheduling metadata when the product defines it. Do not infer a timezone from the server.
- Time-based rules (cancellation cutoff, completion, no-show grace) must use server time and be tested at exact boundary conditions.
- Return a conflict for stale or invalid transitions; do not silently overwrite a concurrent change.

## Gaps to resolve before implementation

1. **Cancellation policy:** May either party cancel a confirmed booking at any time, or is there a cutoff? Is a cancellation reason required, and which reason codes are allowed?
2. **No-show policy:** Should `no_show` be included in the first release? What grace period applies, and may only the provider mark it?
3. **Rescheduling:** Is rescheduling patient-initiated, provider-initiated, or both? Does the other party need to approve? What happens to the original slot while approval is pending?
4. **Provider cancellation:** Must the provider supply a reason and trigger a patient notification?
5. **Notifications:** Which channels and delivery expectations are required? No external notification integration is assumed.
6. **Administrative correction:** Is a privileged correction workflow required, and who may use it?
7. **Patient visibility:** Which patient contact/profile fields are visible to a provider before confirmation and after cancellation?
8. **Scheduling timezone:** Is timezone attached to the provider profile, facility, or each slot?

No cancellation deadline, grace period, refund rule, notification channel, or retention period is invented by this ADR.

## Implementation acceptance criteria

- State transition rules are actor-aware and have table-driven tests for every allowed and denied actor/state pair.
- Patient/provider ownership is enforced in the persistence operation and tested with cross-owner IDs.
- Production route registration is verified to require the intended roles.
- Booking creation and transitions remain transactional under concurrent requests.
- Slot reservation/release invariants are covered by PostgreSQL integration tests.
- Terminal states cannot be reopened through patient or clinician endpoints.
- Audit events are atomic with transitions and contain no clinical payloads.
- Idempotent retries do not create duplicate bookings or duplicate transition effects.
- OpenAPI contracts describe status enums, actor permissions, conflict responses, and request/response shapes.
- No deployment, external notification delivery, or production data migration occurs without explicit approval.

## Non-goals

- No microservice extraction.
- No general patient-record access grant from booking.
- No automated clinical decision-making.
- No billing, payment, refund, or insurance workflow.
- No notification provider selection.
- No implementation of unresolved cancellation, rescheduling, notification, or administrative policies until they are approved.


## Approval and implementation note (2027-01-01)

The approved lifecycle is enforced in the Go domain/store and PostgreSQL status constraint. The `no_show` status is terminal and retains its historical slot association. Both `completed` and `no_show` are rejected until the scheduled slot end. The current implementation does not apply a non-zero no-show grace period; this remains an explicit follow-up decision.
