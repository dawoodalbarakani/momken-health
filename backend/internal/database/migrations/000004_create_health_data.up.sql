CREATE TABLE momken.medical_records (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
 title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
 record_type TEXT NOT NULL CHECK (record_type IN ('visit','lab','imaging','prescription','vaccination','discharge','other')),
 facility TEXT,
 clinician TEXT,
 record_date DATE NOT NULL,
 summary TEXT,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX medical_records_patient_date_idx ON momken.medical_records(patient_id,record_date DESC);
CREATE TABLE momken.health_measurements (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
 metric TEXT NOT NULL CHECK (metric IN ('weight_kg','height_cm','blood_pressure_systolic','blood_pressure_diastolic','heart_rate_bpm','temperature_c','oxygen_saturation_pct','blood_glucose_mmol')),
 value NUMERIC(10,3) NOT NULL,
 unit TEXT NOT NULL,
 measured_at TIMESTAMPTZ NOT NULL,
 source TEXT NOT NULL DEFAULT 'manual',
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX health_measurements_patient_date_idx ON momken.health_measurements(patient_id,measured_at DESC);
