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

## Phone OTP identity baseline (Phase 1, task 3)
- Phone identifiers are normalized to E.164; Yemen mobile numbers use the `+967` country prefix.
- OTPs are six digits, expire after five minutes, and are stored only as HMAC-SHA-256 digests bound to the phone number. The HMAC key is required through `OTP_HMAC_SECRET` and must be at least 32 characters.
- OTP issuance is limited to three challenges per phone in a rolling 15-minute window; verification is limited to five attempts per challenge. Challenge consumption is atomic and one-time.
- Session tokens are generated from cryptographically secure random bytes; only SHA-256 token digests are stored. Sessions expire after 30 days and can be revoked.
- New accounts receive the `patient` role. Role checks and session authentication are server-side; health-resource handlers must use the authenticated user context and enforce patient ownership.
- SMS delivery is an explicit adapter boundary. Until a provider is configured, OTP requests fail closed with `503 otp_delivery_unavailable`; no OTP is written to logs or returned by the API.
- Do not use phone number alone as proof of identity after onboarding; require a fresh verified session for protected operations.

## Android session storage
- Access tokens are encrypted at rest using AES-256/GCM with a non-exportable Android Keystore key; the IV and ciphertext are stored in app-private preferences.
- The app disables Android backup for session data. Sign-out revokes the backend session and clears encrypted local state.
- The fixed OTP is enabled only by the backend when `APP_ENV=development`; configuration rejects it in any other environment. The OTP hint is compiled only into the Android debug BuildConfig.
- Cleartext HTTP is permitted only by the Android debug manifest for local testing. Release builds use the HTTPS API base URL.
