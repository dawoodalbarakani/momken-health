DELETE FROM momken.user_roles WHERE role = 'demo_agent';
ALTER TABLE momken.user_roles DROP CONSTRAINT IF EXISTS user_roles_role_check;
ALTER TABLE momken.user_roles ADD CONSTRAINT user_roles_role_check
    CHECK (role IN ('patient','caregiver','clinician','provider_admin','platform_admin'));
