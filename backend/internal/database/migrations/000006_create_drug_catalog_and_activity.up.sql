-- Normalized bilingual medicine reference catalog. Clinical content is curated
-- and versioned; barcode matches identify a package, never a treatment decision.
CREATE TABLE momken.drug_ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    inn_en TEXT NOT NULL,
    inn_ar TEXT NOT NULL DEFAULT '',
    synonyms JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX drug_ingredients_inn_en_unique_idx ON momken.drug_ingredients(lower(inn_en));
CREATE TABLE momken.drug_manufacturers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name_en TEXT NOT NULL,
    name_ar TEXT NOT NULL DEFAULT '',
    country_code CHAR(2),
    website TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE momken.drug_products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    brand_name_en TEXT NOT NULL,
    brand_name_ar TEXT NOT NULL DEFAULT '',
    generic_name_en TEXT NOT NULL,
    generic_name_ar TEXT NOT NULL DEFAULT '',
    dosage_form TEXT NOT NULL,
    route TEXT NOT NULL,
    strength TEXT NOT NULL,
    strength_normalized TEXT NOT NULL,
    manufacturer_id UUID REFERENCES momken.drug_manufacturers(id),
    prescription_status TEXT NOT NULL DEFAULT 'unknown'
      CHECK (prescription_status IN ('prescription','otc','controlled','unknown')),
    description_en TEXT NOT NULL DEFAULT '',
    description_ar TEXT NOT NULL DEFAULT '',
    usage_instructions_en TEXT NOT NULL DEFAULT '',
    usage_instructions_ar TEXT NOT NULL DEFAULT '',
    warnings_en TEXT NOT NULL DEFAULT '',
    warnings_ar TEXT NOT NULL DEFAULT '',
    storage_en TEXT NOT NULL DEFAULT '',
    storage_ar TEXT NOT NULL DEFAULT '',
    source_name TEXT NOT NULL DEFAULT '',
    source_reference TEXT NOT NULL DEFAULT '',
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX drug_products_brand_en_idx ON momken.drug_products(lower(brand_name_en));
CREATE INDEX drug_products_generic_en_idx ON momken.drug_products(lower(generic_name_en));
CREATE TABLE momken.drug_product_ingredients (
    product_id UUID NOT NULL REFERENCES momken.drug_products(id) ON DELETE CASCADE,
    ingredient_id UUID NOT NULL REFERENCES momken.drug_ingredients(id),
    amount TEXT NOT NULL,
    PRIMARY KEY(product_id, ingredient_id)
);
CREATE INDEX drug_composition_equivalence_idx ON momken.drug_product_ingredients(ingredient_id, product_id);
CREATE TABLE momken.drug_packages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL REFERENCES momken.drug_products(id) ON DELETE CASCADE,
    barcode TEXT NOT NULL UNIQUE,
    package_description_en TEXT NOT NULL DEFAULT '',
    package_description_ar TEXT NOT NULL DEFAULT '',
    pack_size TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE momken.drug_country_availability (
    product_id UUID NOT NULL REFERENCES momken.drug_products(id) ON DELETE CASCADE,
    country_code CHAR(2) NOT NULL,
    local_brand_name TEXT NOT NULL DEFAULT '',
    registration_number TEXT NOT NULL DEFAULT '',
    supplier_name TEXT NOT NULL DEFAULT '',
    availability_status TEXT NOT NULL DEFAULT 'unknown'
      CHECK (availability_status IN ('available','unavailable','unknown')),
    verified_at TIMESTAMPTZ,
    PRIMARY KEY(product_id, country_code, registration_number)
);
CREATE TABLE momken.drug_interactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ingredient_a UUID NOT NULL REFERENCES momken.drug_ingredients(id),
    ingredient_b UUID NOT NULL REFERENCES momken.drug_ingredients(id),
    severity TEXT NOT NULL CHECK (severity IN ('minor','moderate','major','contraindicated')),
    summary_en TEXT NOT NULL,
    summary_ar TEXT NOT NULL,
    source_name TEXT NOT NULL,
    source_reference TEXT NOT NULL,
    verified_at TIMESTAMPTZ,
    CHECK (ingredient_a <> ingredient_b)
);
CREATE TABLE momken.patient_activity_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id UUID NOT NULL REFERENCES momken.users(id) ON DELETE CASCADE,
    event_type TEXT NOT NULL,
    entity_type TEXT NOT NULL,
    entity_id UUID,
    summary_en TEXT NOT NULL DEFAULT '',
    summary_ar TEXT NOT NULL DEFAULT '',
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX patient_activity_timeline_idx ON momken.patient_activity_events(patient_id, occurred_at DESC);
