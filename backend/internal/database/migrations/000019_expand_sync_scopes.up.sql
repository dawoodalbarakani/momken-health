ALTER TABLE momken.patient_sync_consents
    DROP CONSTRAINT patient_sync_consents_scope_check,
    ADD CONSTRAINT patient_sync_consents_scope_check
        CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','reminders','care_plans','journal','activity'));

ALTER TABLE momken.patient_encrypted_sync_snapshots
    DROP CONSTRAINT patient_encrypted_sync_snapshots_scope_check,
    ADD CONSTRAINT patient_encrypted_sync_snapshots_scope_check
        CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','reminders','care_plans','journal','activity'));

ALTER TABLE momken.patient_sync_idempotency
    DROP CONSTRAINT patient_sync_idempotency_scope_check,
    ADD CONSTRAINT patient_sync_idempotency_scope_check
        CHECK (scope IN ('profile','medical_records','medications','appointments','measurements','reminders','care_plans','journal','activity'));
