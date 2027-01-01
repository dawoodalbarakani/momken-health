-- Revert only the schema default. The privacy backfill and removal of
-- derived journal activity events are intentionally not reversed: doing so
-- would re-expose entries without evidence of an explicit sharing choice.
ALTER TABLE momken.patient_journal_entries
    ALTER COLUMN is_private SET DEFAULT FALSE;
