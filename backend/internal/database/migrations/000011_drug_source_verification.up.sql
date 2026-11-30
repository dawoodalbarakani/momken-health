ALTER TABLE momken.drug_reference_sources
  ADD COLUMN IF NOT EXISTS verification_evidence_url TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS verification_notes TEXT NOT NULL DEFAULT '';
