CREATE TABLE momken.patient_profiles (
    user_id UUID PRIMARY KEY REFERENCES momken.users(id) ON DELETE CASCADE,
    full_name TEXT NOT NULL DEFAULT '',
    date_of_birth DATE,
    sex TEXT CHECK (sex IS NULL OR sex IN ('female','male','other','prefer_not_to_say')),
    blood_type TEXT,
    height_cm NUMERIC(5,2) CHECK (height_cm IS NULL OR (height_cm >= 30 AND height_cm <= 260)),
    weight_kg NUMERIC(6,2) CHECK (weight_kg IS NULL OR (weight_kg >= 1 AND weight_kg <= 500)),
    emergency_contact_name TEXT,
    emergency_contact_phone TEXT,
    allergies TEXT,
    conditions TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
