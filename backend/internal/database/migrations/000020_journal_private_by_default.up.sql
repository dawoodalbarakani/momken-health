-- New journal entries are private unless the patient explicitly opts into sharing.
ALTER TABLE momken.patient_journal_entries
    ALTER COLUMN is_private SET DEFAULT TRUE;

-- Legacy false values may have come from the old implicit default, so they are
-- not evidence of an explicit sharing choice. Protect them as private.
UPDATE momken.patient_journal_entries
SET is_private = TRUE
WHERE is_private = FALSE;

-- Journal activity rows contain the entry title. Remove these derived timeline
-- records because legacy visibility cannot be tied to an explicit opt-in.
DELETE FROM momken.patient_activity_events
WHERE entity_type = 'journal_entry';
