ALTER TABLE momken.patient_care_items DROP CONSTRAINT patient_care_items_kind_check;
ALTER TABLE momken.patient_care_items ADD CONSTRAINT patient_care_items_kind_check CHECK (kind IN ('appointments','medications','measurements','reminders','goals'));
CREATE INDEX patient_care_items_active_goals_idx ON momken.patient_care_items(patient_id, created_at DESC) WHERE kind='goals' AND status='active';
