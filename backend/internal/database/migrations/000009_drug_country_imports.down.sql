DROP TABLE IF EXISTS momken.drug_import_batches;
ALTER TABLE momken.drug_reference_sources DROP COLUMN IF EXISTS notes;
ALTER TABLE momken.drug_reference_sources DROP COLUMN IF EXISTS last_checked_at;
ALTER TABLE momken.drug_reference_sources DROP COLUMN IF EXISTS source_version;
