# ADR-002: Treat the Android Encrypted File Vault as the Current Persistence Boundary

- **Status:** Proposed
- **Date:** 2027-01-01
- **Context:** The inspected Android implementation uses a versioned JSON snapshot, AES-GCM encryption, an Android Keystore-held key and AtomicFile persistence. It also models a sync outbox. Room is not the active persistence implementation at the discovery baseline.
- **Decision:** Document and test the encrypted file vault as the current local persistence mechanism. Keep encryption and key lifecycle concerns behind a storage interface. Do not introduce Room or migrate formats as part of documentation-only discovery.
- **Consequences:** The implementation must own schema versioning, atomic writes, corruption handling, migration, backup exclusion/inclusion rules, key invalidation and restore behavior. Large or query-heavy datasets may later justify a database-backed local store, but that requires a separate migration ADR and threat review.
- **Required tests:** Round-trip encryption, tamper detection, interrupted writes, unsupported schema version, missing/invalidated Keystore key, backup/restore and outbox durability.
