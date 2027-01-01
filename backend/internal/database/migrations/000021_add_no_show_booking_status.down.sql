UPDATE momken.appointment_bookings
SET status = 'cancelled', updated_at = now()
WHERE status = 'no_show';

ALTER TABLE momken.appointment_bookings
    DROP CONSTRAINT appointment_bookings_status_check;

ALTER TABLE momken.appointment_bookings
    ADD CONSTRAINT appointment_bookings_status_check
    CHECK (status IN ('requested','confirmed','rejected','cancelled','completed'));
