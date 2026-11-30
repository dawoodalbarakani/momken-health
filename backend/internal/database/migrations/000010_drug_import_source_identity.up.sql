CREATE UNIQUE INDEX IF NOT EXISTS drug_products_source_reference_unique_idx
ON momken.drug_products(source_id, source_reference)
WHERE source_id IS NOT NULL AND source_reference <> '';
