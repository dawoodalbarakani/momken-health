package drugs

import (
	"encoding/json"
	"testing"
)

func TestParseImportSubmissionRejectsInvalidProductPayloadBeforeStaging(t *testing.T) {
	payload := ImportPayload{Products: []ImportProduct{{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg"}}}
	raw, _ := json.Marshal(importSubmission{SourceID: "00000000-0000-4000-8000-000000000001", CountryCode: "YE", SourceVersion: "2026-11", Payload: rawJSON(payload)})
	if _, _, err := parseImportSubmission(raw); err == nil {
		t.Fatal("invalid medicine payload was staged")
	}
}

func TestParseImportSubmissionAcceptsValidatedPayloadAndNormalizesCountry(t *testing.T) {
	payload := ImportPayload{Products: []ImportProduct{{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg", SourceReference: "https://regulator.example/item/1", Ingredients: []ImportIngredient{{Name: "Example INN", Amount: "500 mg"}}}}}
	raw, _ := json.Marshal(importSubmission{SourceID: "00000000-0000-4000-8000-000000000001", CountryCode: "ye", SourceVersion: "2026-11", Payload: rawJSON(payload)})
	in, checksum, err := parseImportSubmission(raw)
	if err != nil {
		t.Fatalf("valid submission rejected: %v", err)
	}
	if in.CountryCode != "YE" {
		t.Fatalf("country not normalized: %q", in.CountryCode)
	}
	if len(checksum) != 64 {
		t.Fatalf("expected SHA-256 checksum, got %q", checksum)
	}
}

func rawJSON(v any) json.RawMessage {
	b, _ := json.Marshal(v)
	return b
}

func TestParseImportSubmissionRejectsTrailingJSON(t *testing.T) {
	payload := ImportPayload{Products: []ImportProduct{{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg", SourceReference: "https://regulator.example/item/1", Ingredients: []ImportIngredient{{Name: "Example INN", Amount: "500 mg"}}}}}
	body, _ := json.Marshal(importSubmission{SourceID: "00000000-0000-4000-8000-000000000001", CountryCode: "YE", SourceVersion: "2026-11", Payload: rawJSON(payload)})
	body = append(body, []byte(` {"unexpected":true}`)...)
	if _, _, err := parseImportSubmission(body); err == nil {
		t.Fatal("trailing JSON value accepted")
	}
}

func TestValidateImportPayloadRejectsDuplicateBarcodeAcrossProducts(t *testing.T) {
	product := ImportProduct{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg", SourceReference: "https://regulator.example/item/1", Ingredients: []ImportIngredient{{Name: "Example INN", Amount: "500 mg"}}, Packages: []ImportPackage{{Barcode: "4006381333931"}}}
	second := product
	second.BrandName = "Example 2"
	second.SourceReference = "https://regulator.example/item/2"
	if err := ValidateImportPayload(ImportPayload{Products: []ImportProduct{product, second}}); err == nil {
		t.Fatal("duplicate barcode across products accepted")
	}
}

func TestValidateImportSourceReferencesRequiresVerifiedSourceHost(t *testing.T) {
	payload := ImportPayload{Products: []ImportProduct{{SourceReference: "https://egateway-ysbda.com/drugs/123"}}}
	if err := validateImportSourceReferences(payload, "https://egateway-ysbda.com"); err != nil {
		t.Fatalf("same verified source host rejected: %v", err)
	}
	payload.Products[0].SourceReference = "https://unrelated.example/drugs/123"
	if err := validateImportSourceReferences(payload, "https://egateway-ysbda.com"); err == nil {
		t.Fatal("off-domain source reference accepted")
	}
}

func TestValidateImportSourceReferencesRejectsDuplicateSourceReferences(t *testing.T) {
	payload := ImportPayload{Products: []ImportProduct{{SourceReference: "https://egateway-ysbda.com/drugs/123"}, {SourceReference: "https://egateway-ysbda.com/drugs/123"}}}
	if err := validateImportSourceReferences(payload, "https://egateway-ysbda.com"); err == nil {
		t.Fatal("duplicate source reference accepted")
	}
}
