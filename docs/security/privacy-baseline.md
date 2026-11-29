# Security & Privacy Baseline

This document is an engineering baseline, not a legal compliance certification. Requirements must be reviewed against the laws, health regulations and data residency obligations of each launch market.

## Data classification
Treat medical records, medications, measurements, identity attributes, documents, consent records and device-linked health data as sensitive. Apply least privilege and minimize collection.

## Required controls
- TLS in transit and encryption at rest.
- Android local encryption with Android Keystore-backed key protection.
- Server-side authorization on every protected operation.
- Patient ownership and consent validation before read, write, export or sharing.
- Append-only audit for sensitive record access and sharing decisions.
- Short-lived, scoped access to private medical documents.
- Secret management outside source control.
- No real patient data in development fixtures, tests, logs or screenshots.
- No sensitive values in notification previews or analytics.
- Data export and deletion workflows with explicit user confirmation and auditable outcomes.
- Documented retention and backup deletion policy before production launch.

## Consent
Consent must be specific to purpose, recipient, data categories and duration. Record the decision and version of the notice. Revocation must prevent future access and sharing; already disclosed copies require a documented handling policy.

## AI
AI is opt-in and disabled by default. Do not transmit health data to an AI provider without separate, informed, revocable consent that identifies the purpose and provider. AI must not diagnose, prescribe, or change medication or dosage.

## Operational readiness
Before production: threat model, dependency review, penetration testing, backup/restore rehearsal, incident response plan, access review, data residency review and local legal/clinical review.
