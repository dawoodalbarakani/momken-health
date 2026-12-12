DELETE FROM momken.patient_care_items WHERE kind='goals';
DROP INDEX IF EXISTS momken.patient_care_items_active_goals_idx;
ALTER TABLE momken.patient_care_items DROP CONSTRAINT patient_care_items_kind_check;
ALTER TABLE momken.patient_care_items ADD CONSTRAINT patient_care_items_kind_check CHECK (kind IN ('appointments','medications','measurements','reminders'));
