CREATE TABLE momken.patient_health_connect_consents (
 patient_id UUID PRIMARY KEY REFERENCES momken.users(id) ON DELETE CASCADE,
 enabled_at TIMESTAMPTZ,
 revoked_at TIMESTAMPTZ,
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CHECK (enabled_at IS NULL OR revoked_at IS NULL OR revoked_at >= enabled_at)
);
CREATE TABLE momken.patient_health_connect_records (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
 record_id TEXT NOT NULL CHECK (length(record_id) BETWEEN 1 AND 255),
 metric TEXT NOT NULL CHECK (metric IN ('steps','sleep_duration')),
 value NUMERIC(14,3) NOT NULL CHECK (value >= 0),
 unit TEXT NOT NULL CHECK (unit IN ('count','minutes')),
 recorded_at TIMESTAMPTZ NOT NULL,
 source_package TEXT NOT NULL CHECK (length(source_package) BETWEEN 1 AND 255),
 synced_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 UNIQUE(patient_id,record_id)
);
CREATE INDEX patient_health_connect_records_patient_time_idx ON momken.patient_health_connect_records(patient_id,recorded_at DESC);
