ALTER TABLE momken.drug_reference_sources
  ADD COLUMN IF NOT EXISTS source_version TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS last_checked_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS notes TEXT NOT NULL DEFAULT '';

CREATE TABLE momken.drug_import_batches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  source_id UUID NOT NULL REFERENCES momken.drug_reference_sources(id),
  country_code CHAR(2) NOT NULL,
  source_version TEXT NOT NULL,
  checksum_sha256 CHAR(64) NOT NULL,
  payload JSONB NOT NULL,
  status TEXT NOT NULL DEFAULT 'pending_review' CHECK (status IN ('pending_review','approved','rejected','imported')),
  created_by UUID NOT NULL REFERENCES momken.users(id),
  reviewed_by UUID REFERENCES momken.users(id),
  reviewed_at TIMESTAMPTZ,
  imported_at TIMESTAMPTZ,
  rejection_reason TEXT NOT NULL DEFAULT '',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(source_id, country_code, source_version, checksum_sha256)
);
CREATE INDEX drug_import_batches_review_idx ON momken.drug_import_batches(status, created_at DESC);
CREATE INDEX drug_import_batches_country_idx ON momken.drug_import_batches(country_code, created_at DESC);

-- Candidate official Yemeni regulator source. It is deliberately inactive until
-- an administrator verifies current ownership, data terms, and feed integrity.
INSERT INTO momken.drug_reference_sources(source_name,base_url,country_code,trust_level,active,notes)
VALUES ('Supreme Authority for Drugs and Medical Appliances - Yemen (Aden gateway)',
        'https://egateway-ysbda.com','YE','national_regulator',FALSE,
        'Candidate source identified from the authority app listing. Pending manual verification and approval; not eligible for equivalence yet.')
ON CONFLICT DO NOTHING;
