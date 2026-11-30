CREATE TABLE momken.patient_care_items (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
 kind TEXT NOT NULL CHECK (kind IN ('appointments','medications','measurements','reminders')),
 title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
 status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active','completed','cancelled','archived')),
 starts_at TIMESTAMPTZ,
 due_at TIMESTAMPTZ,
 payload JSONB NOT NULL DEFAULT '{}'::jsonb,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX patient_care_items_patient_kind_created_idx ON momken.patient_care_items(patient_id,kind,created_at DESC);
CREATE INDEX patient_care_items_patient_schedule_idx ON momken.patient_care_items(patient_id,starts_at) WHERE starts_at IS NOT NULL;
