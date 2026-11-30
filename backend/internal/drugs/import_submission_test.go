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
