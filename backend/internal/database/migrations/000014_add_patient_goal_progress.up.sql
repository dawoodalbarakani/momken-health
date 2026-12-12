CREATE UNIQUE INDEX patient_care_items_id_patient_uidx ON momken.patient_care_items(id,patient_id);
CREATE TABLE momken.patient_goal_progress (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
 goal_id UUID NOT NULL,
 value NUMERIC(14,4) NOT NULL CHECK (value >= 0),
 unit TEXT NOT NULL CHECK (length(unit) BETWEEN 1 AND 32),
 source TEXT NOT NULL DEFAULT 'manual' CHECK (source IN ('manual','android_health_connect','provider_import')),
 note TEXT NOT NULL DEFAULT '' CHECK (length(note) <= 500),
 recorded_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 CONSTRAINT patient_goal_progress_goal_patient_fk FOREIGN KEY (goal_id,patient_id) REFERENCES momken.patient_care_items(id,patient_id) ON DELETE CASCADE
);
CREATE INDEX patient_goal_progress_patient_goal_recorded_idx ON momken.patient_goal_progress(patient_id,goal_id,recorded_at ASC);
