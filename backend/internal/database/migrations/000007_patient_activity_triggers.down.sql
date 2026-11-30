DROP TRIGGER IF EXISTS patient_profile_activity_trigger ON momken.patient_profiles;
DROP FUNCTION IF EXISTS momken.capture_profile_activity();
DROP TRIGGER IF EXISTS patient_care_activity_trigger ON momken.patient_care_items;
DROP FUNCTION IF EXISTS momken.capture_care_activity();
