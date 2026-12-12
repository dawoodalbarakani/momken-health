CREATE TABLE momken.provider_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES momken.users(id) ON DELETE CASCADE,
    display_name TEXT NOT NULL CHECK (length(btrim(display_name)) BETWEEN 1 AND 160),
    specialty TEXT NOT NULL CHECK (length(btrim(specialty)) BETWEEN 1 AND 120),
    facility_name TEXT NOT NULL CHECK (length(btrim(facility_name)) BETWEEN 1 AND 160),
    location TEXT NOT NULL CHECK (length(btrim(location)) BETWEEN 1 AND 240),
    bio TEXT NOT NULL DEFAULT '' CHECK (length(bio) <= 1000),
    visit_modes TEXT NOT NULL CHECK (visit_modes <> ''),
    is_published BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX provider_profiles_directory_idx ON momken.provider_profiles(specialty, location) WHERE is_published = true;

CREATE TABLE momken.provider_slots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id UUID NOT NULL REFERENCES momken.provider_profiles(id) ON DELETE CASCADE,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    visit_modes TEXT NOT NULL CHECK (visit_modes <> ''),
    status TEXT NOT NULL DEFAULT 'available' CHECK (status IN ('available','booked','blocked')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (ends_at > starts_at),
    UNIQUE(provider_id, starts_at, ends_at)
);
CREATE INDEX provider_slots_available_idx ON momken.provider_slots(provider_id, starts_at) WHERE status = 'available';

CREATE TABLE momken.appointment_bookings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    provider_id UUID NOT NULL REFERENCES momken.provider_profiles(id) ON DELETE RESTRICT,
    slot_id UUID NOT NULL REFERENCES momken.provider_slots(id) ON DELETE RESTRICT,
    visit_type TEXT NOT NULL CHECK (visit_type IN ('consultation','follow-up','checkup')),
    visit_mode TEXT NOT NULL CHECK (visit_mode IN ('in-person','video','phone')),
    notes TEXT NOT NULL DEFAULT '' CHECK (length(notes) <= 1000),
    status TEXT NOT NULL DEFAULT 'requested' CHECK (status IN ('requested','confirmed','rejected','cancelled','completed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX appointment_bookings_one_active_per_slot_idx ON momken.appointment_bookings(slot_id) WHERE status IN ('requested','confirmed');
CREATE INDEX appointment_bookings_patient_idx ON momken.appointment_bookings(patient_id, created_at DESC);
CREATE INDEX appointment_bookings_provider_idx ON momken.appointment_bookings(provider_id, created_at DESC);
