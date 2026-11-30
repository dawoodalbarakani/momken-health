package drugs

import (
	"testing"
	"time"
)

func TestEquivalentRequiresVerifiedSourceAndExactClinicalMatch(t *testing.T) {
	now := time.Now()
	base := Product{ID: "a", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "National drug registry", SourceReference: "https://registry.example/a", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}
	cases := []struct {
		name      string
		candidate Product
		want      bool
	}{
		{"exact verified composition", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "Official registry", SourceReference: "https://registry.example/b", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}, true},
		{"different active ingredient", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "registry", SourceReference: "https://registry.example", Ingredients: []Ingredient{{Name: "ibuprofen", Amount: "500 mg"}}}, false},
		{"different strength", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "250 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "registry", SourceReference: "https://registry.example", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "250 mg"}}}, false},
		{"different form", Product{ID: "b", DosageForm: "syrup", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "registry", SourceReference: "https://registry.example", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}, false},
		{"untrusted source", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, SourceName: "unknown", SourceReference: "https://registry.example", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}, false},
		{"unverified", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}, false},
		{"missing source reference", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "registry", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}}}, false},
		{"different ingredient count", Product{ID: "b", DosageForm: "tablet", Route: "oral", StrengthNormalized: "500 mg", VerifiedAt: &now, TrustedSource: true, SourceName: "registry", SourceReference: "https://registry.example", Ingredients: []Ingredient{{Name: "paracetamol", Amount: "500 mg"}, {Name: "caffeine", Amount: "30 mg"}}}, false},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			if got := IsEquivalent(base, tc.candidate); got != tc.want {
				t.Fatalf("IsEquivalent()=%v want %v", got, tc.want)
			}
		})
	}
}
