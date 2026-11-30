CREATE OR REPLACE FUNCTION momken.capture_care_activity() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    target_patient UUID;
    target_id UUID;
    target_kind TEXT;
    target_title TEXT;
    operation TEXT := lower(TG_OP);
BEGIN
    IF TG_OP = 'DELETE' THEN
        target_patient := OLD.patient_id; target_id := OLD.id; target_kind := OLD.kind; target_title := OLD.title;
    ELSE
        target_patient := NEW.patient_id; target_id := NEW.id; target_kind := NEW.kind; target_title := NEW.title;
    END IF;
    INSERT INTO momken.patient_activity_events(patient_id,event_type,entity_type,entity_id,summary_en,summary_ar,metadata)
    VALUES(target_patient, operation, target_kind, target_id,
      initcap(operation) || ' ' || target_kind || ': ' || target_title,
      CASE operation WHEN 'insert' THEN 'إضافة' WHEN 'update' THEN 'تحديث' ELSE 'حذف' END || ' ' || target_title,
      jsonb_build_object('source','patient_care_items'));
    IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER patient_care_activity_trigger
AFTER INSERT OR UPDATE OR DELETE ON momken.patient_care_items
FOR EACH ROW EXECUTE FUNCTION momken.capture_care_activity();

CREATE OR REPLACE FUNCTION momken.capture_profile_activity() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE target_patient UUID;
BEGIN
    target_patient := COALESCE(NEW.user_id, OLD.user_id);
    INSERT INTO momken.patient_activity_events(patient_id,event_type,entity_type,summary_en,summary_ar,metadata)
    VALUES(target_patient, lower(TG_OP), 'health_profile',
      CASE WHEN TG_OP='INSERT' THEN 'Created health profile' ELSE 'Updated health profile' END,
      CASE WHEN TG_OP='INSERT' THEN 'إنشاء الملف الصحي' ELSE 'تحديث الملف الصحي' END,
      jsonb_build_object('source','patient_profiles'));
    RETURN COALESCE(NEW, OLD);
END $$;
CREATE TRIGGER patient_profile_activity_trigger
AFTER INSERT OR UPDATE ON momken.patient_profiles
FOR EACH ROW EXECUTE FUNCTION momken.capture_profile_activity();
