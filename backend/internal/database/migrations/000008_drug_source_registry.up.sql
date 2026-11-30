-- A product is eligible for equivalence only when its source is explicitly
-- reviewed and activated by a catalog administrator.
CREATE TABLE momken.drug_reference_sources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_name TEXT NOT NULL,
    base_url TEXT NOT NULL,
    country_code CHAR(2),
    trust_level TEXT NOT NULL CHECK (trust_level IN ('national_regulator','government','recognized_reference')),
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_by UUID REFERENCES momken.users(id),
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (base_url LIKE 'https://%')
);
ALTER TABLE momken.drug_products ADD COLUMN source_id UUID REFERENCES momken.drug_reference_sources(id);
CREATE INDEX drug_products_source_verified_idx ON momken.drug_products(source_id, verified_at) WHERE verified_at IS NOT NULL;
CREATE INDEX drug_packages_barcode_idx ON momken.drug_packages(barcode);

CREATE UNIQUE INDEX drug_reference_sources_base_url_unique_idx ON momken.drug_reference_sources(lower(base_url));
