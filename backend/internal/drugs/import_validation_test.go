package drugs

import "testing"

func TestValidateImportPayloadRequiresSourceReferenceAndComposition(t *testing.T) {
	valid := ImportPayload{Products: []ImportProduct{{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg", SourceReference: "https://regulator.example/item/1", Ingredients: []ImportIngredient{{Name: "Example INN", Amount: "500 mg"}}, Packages: []ImportPackage{{Barcode: "6291234567894"}}}}}
	if err := ValidateImportPayload(valid); err != nil {
		t.Fatalf("valid payload rejected: %v", err)
	}
	valid.Products[0].SourceReference = ""
	if err := ValidateImportPayload(valid); err == nil {
		t.Fatal("missing source reference accepted")
	}
}

func TestValidateImportPayloadRejectsMalformedGTIN(t *testing.T) {
	p := ImportPayload{Products: []ImportProduct{{BrandName: "Example", GenericName: "Example INN", Form: "tablet", Route: "oral", Strength: "500 mg", StrengthNormalized: "500mg", SourceReference: "https://regulator.example/item/1", Ingredients: []ImportIngredient{{Name: "Example INN", Amount: "500 mg"}}, Packages: []ImportPackage{{Barcode: "12345"}}}}}
	if err := ValidateImportPayload(p); err == nil {
		t.Fatal("invalid barcode accepted")
	}
}
