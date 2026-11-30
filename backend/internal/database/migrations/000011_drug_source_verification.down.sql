ALTER TABLE momken.drug_reference_sources
  DROP COLUMN IF EXISTS verification_notes,
  DROP COLUMN IF EXISTS verification_evidence_url;
