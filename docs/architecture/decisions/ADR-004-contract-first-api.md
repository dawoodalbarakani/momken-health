# ADR-004: Expand API Contracts Before Changing Public Route Behavior

- **Status:** Proposed
- **Date:** 2027-01-01
- **Context:** The contracts inventory contains `contracts/openapi/auth.yaml`, while the backend exposes multiple patient, care, sync, Health Connect, provider and appointment domains.
- **Decision:** Maintain OpenAPI 3.x contracts for every externally consumed API group. Treat the contract as a versioned compatibility surface for Android and Admin clients. Validate contract/schema drift in CI.
- **Consequences:** Routes need stable operation IDs, explicit security declarations, common error envelopes, pagination and idempotency semantics. Client-supplied patient identifiers must not be treated as authorization. Mobile compatibility and deprecation windows must be documented.
- **Non-goal:** This ADR does not prescribe a new API framework or require an immediate rewrite of existing handlers.
