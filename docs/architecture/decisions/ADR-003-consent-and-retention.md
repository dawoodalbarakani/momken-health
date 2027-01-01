# ADR-003: Separate Consent Revocation from Data Deletion

- **Status:** Open — product/privacy policy decision required
- **Date:** 2027-01-01
- **Context:** Health Connect revocation currently deletes imported Health Connect records. Sync Vault revocation prevents further consented operations but the existing tests specify that the encrypted snapshot is not deleted. These are distinct data products with different recovery and backup characteristics.
- **Decision:** Do not silently unify the two behaviors. Model separately: (1) stop future collection/sync, (2) revoke future access, (3) delete active server copies, (4) expire backups/replicas, and (5) retain minimum audit evidence. Define each action by data scope and purpose.
- **Open questions:** Does Sync Vault revocation retain the last encrypted snapshot for user-initiated restore? Is immediate deletion offered separately? What is the backup expiry window? How are deletion requests propagated to replicas and logs? Which audit metadata must remain?
- **Required safeguards:** Consent changes and sync writes must be transactionally ordered. No sync write may succeed after revocation has taken effect. Deletion must be idempotent and auditable. Retention periods require explicit policy approval; do not invent them in code.
- **Consequences:** Implementation of destructive deletion semantics is blocked until product/privacy policy is approved.

## Implementation update — 2027-01-01

The SQL store now serializes snapshot reads, writes, explicit deletes, and consent grants/revocations with the same transaction-scoped advisory lock keyed by authenticated user and scope. A revocation waits for an already-running operation on that scope; after the revocation transaction commits, later reads and writes observe the revoked consent and are rejected. The encrypted snapshot is intentionally retained on revocation: deletion and backup expiry remain separate policy decisions and are not inferred from consent withdrawal. PostgreSQL integration coverage exercises lock contention and verifies that a write after committed revocation is rejected.
