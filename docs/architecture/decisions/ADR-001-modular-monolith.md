# ADR-001: Retain the Go Modular Monolith

- **Status:** Proposed
- **Date:** 2027-01-01
- **Context:** The backend is currently a Go modular monolith with domain packages for identity, patient, care, activity, journal, drugs, Health Connect, Sync Vault and appointments. There is no demonstrated operational requirement that justifies independently deployed services.
- **Decision:** Retain one backend deployment unit. Enforce bounded-context ownership, explicit package interfaces, transaction boundaries and dependency direction. Cross-context access must use exported application/service interfaces rather than reaching into another module's persistence implementation.
- **Consequences:** Lower deployment and operational complexity; local transactions remain available. Modules must avoid shared-table coupling and cyclic dependencies. Extract a service only when scale, isolation, team ownership or regulatory boundaries provide measurable justification.
- **Review triggers:** Sustained independent scaling needs, strict fault isolation requirements, or a separately governed data boundary.
