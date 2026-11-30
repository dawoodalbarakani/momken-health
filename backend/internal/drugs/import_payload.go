package drugs

import (
	"errors"
	"fmt"
	"net/url"
	"strings"
)

type ImportPayload struct {
	Products []ImportProduct `json:"products"`
}
type ImportProduct struct {
	BrandName          string             `json:"brand_name"`
	GenericName        string             `json:"generic_name"`
	Form               string             `json:"dosage_form"`
	Route              string             `json:"route"`
	Strength           string             `json:"strength"`
	StrengthNormalized string             `json:"strength_normalized"`
	SourceReference    string             `json:"source_reference"`
	RegistrationNumber string             `json:"registration_number"`
	Manufacturer       string             `json:"manufacturer"`
	Ingredients        []ImportIngredient `json:"ingredients"`
	Packages           []ImportPackage    `json:"packages"`
}
type ImportIngredient struct {
	Name   string `json:"name"`
	Amount string `json:"amount"`
}
type ImportPackage struct {
	Barcode     string `json:"barcode"`
	PackSize    string `json:"pack_size"`
	Description string `json:"description"`
}

func ValidateImportPayload(p ImportPayload) error {
	if len(p.Products) == 0 || len(p.Products) > 10000 {
		return errors.New("products must contain between 1 and 10000 entries")
	}
	seen := map[string]bool{}
	for i, x := range p.Products {
		if strings.TrimSpace(x.BrandName) == "" || strings.TrimSpace(x.GenericName) == "" || strings.TrimSpace(x.Form) == "" || strings.TrimSpace(x.Route) == "" || strings.TrimSpace(x.Strength) == "" || strings.TrimSpace(x.StrengthNormalized) == "" {
			return fmt.Errorf("product %d is missing identity, form, route or strength", i)
		}
		u, e := url.ParseRequestURI(x.SourceReference)
		if e != nil || u.Scheme != "https" || u.Host == "" {
			return fmt.Errorf("product %d requires an HTTPS source_reference", i)
		}
		if len(x.Ingredients) == 0 {
			return fmt.Errorf("product %d has no active ingredients", i)
		}
		for _, v := range x.Ingredients {
			if strings.TrimSpace(v.Name) == "" || strings.TrimSpace(v.Amount) == "" {
				return fmt.Errorf("product %d has incomplete ingredient composition", i)
			}
		}
		for _, v := range x.Packages {
			if !validGTIN(v.Barcode) {
				return fmt.Errorf("product %d contains invalid GTIN barcode", i)
			}
			if seen[v.Barcode] {
				return fmt.Errorf("duplicate barcode %s", v.Barcode)
			}
			seen[v.Barcode] = true
		}
	}
	return nil
}
func validGTIN(s string) bool {
	if len(s) != 8 && len(s) != 12 && len(s) != 13 && len(s) != 14 {
		return false
	}
	sum := 0
	weight := 3
	for i := len(s) - 2; i >= 0; i-- {
		c := s[i]
		if c < '0' || c > '9' {
			return false
		}
		sum += int(c-'0') * weight
		if weight == 3 {
			weight = 1
		} else {
			weight = 3
		}
	}
	c := s[len(s)-1]
	return c >= '0' && c <= '9' && int(c-'0') == (10-sum%10)%10
}
