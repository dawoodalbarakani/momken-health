package drugs

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"net/http"
	"net/url"
	"strings"
	"time"
)

type Ingredient struct {
	Name   string `json:"name"`
	Amount string `json:"amount"`
}
type Product struct {
	ID                 string       `json:"id"`
	BrandNameEN        string       `json:"brand_name_en"`
	BrandNameAR        string       `json:"brand_name_ar"`
	GenericNameEN      string       `json:"generic_name_en"`
	GenericNameAR      string       `json:"generic_name_ar"`
	DosageForm         string       `json:"dosage_form"`
	Route              string       `json:"route"`
	Strength           string       `json:"strength"`
	StrengthNormalized string       `json:"strength_normalized"`
	ManufacturerEN     string       `json:"manufacturer_en"`
	ManufacturerAR     string       `json:"manufacturer_ar"`
	PrescriptionStatus string       `json:"prescription_status"`
	DescriptionEN      string       `json:"description_en"`
	DescriptionAR      string       `json:"description_ar"`
	UsageEN            string       `json:"usage_instructions_en"`
	UsageAR            string       `json:"usage_instructions_ar"`
	WarningsEN         string       `json:"warnings_en"`
	WarningsAR         string       `json:"warnings_ar"`
	SourceName         string       `json:"source_name"`
	SourceReference    string       `json:"source_reference"`
	VerifiedAt         *time.Time   `json:"verified_at,omitempty"`
	TrustedSource      bool         `json:"trusted_source"`
	Ingredients        []Ingredient `json:"ingredients"`
}

func IsEquivalent(a, b Product) bool {
	if a.ID == b.ID || a.VerifiedAt == nil || b.VerifiedAt == nil || strings.TrimSpace(a.SourceName) == "" || strings.TrimSpace(b.SourceName) == "" || !a.TrustedSource || !b.TrustedSource || !trustedReference(a.SourceReference) || !trustedReference(b.SourceReference) {
		return false
	}
	if norm(a.DosageForm) != norm(b.DosageForm) || norm(a.Route) != norm(b.Route) || norm(a.StrengthNormalized) == "" || norm(a.StrengthNormalized) != norm(b.StrengthNormalized) || len(a.Ingredients) == 0 || len(a.Ingredients) != len(b.Ingredients) {
		return false
	}
	left := map[string]string{}
	for _, v := range a.Ingredients {
		k := norm(v.Name)
		if k == "" {
			return false
		}
		left[k] = norm(v.Amount)
	}
	right := map[string]string{}
	for _, v := range b.Ingredients {
		k := norm(v.Name)
		if k == "" {
			return false
		}
		right[k] = norm(v.Amount)
	}
	if len(left) != len(right) {
		return false
	}
	for k, v := range left {
		if right[k] != v {
			return false
		}
	}
	return true
}
func norm(s string) string {
	return strings.Join(strings.Fields(strings.ToLower(strings.TrimSpace(s))), " ")
}
func trustedReference(raw string) bool {
	u, err := url.Parse(strings.TrimSpace(raw))
	return err == nil && u.Scheme == "https" && u.Host != ""
}

type Store interface {
	Search(context.Context, string, int) ([]Product, error)
	ByBarcode(context.Context, string) (Product, error)
	Alternatives(context.Context, string, int) ([]Product, error)
}
type SQLStore struct{ DB *sql.DB }

const productSelect = `SELECT p.id::text,p.brand_name_en,p.brand_name_ar,p.generic_name_en,p.generic_name_ar,p.dosage_form,p.route,p.strength,p.strength_normalized,COALESCE(m.name_en,''),COALESCE(m.name_ar,''),p.prescription_status,p.description_en,p.description_ar,p.usage_instructions_en,p.usage_instructions_ar,p.warnings_en,p.warnings_ar,COALESCE(rs.source_name,p.source_name),p.source_reference,p.verified_at,(COALESCE(rs.active,FALSE) AND rs.trust_level IN ('national_regulator','government','recognized_reference') AND rs.reviewed_at IS NOT NULL),COALESCE((SELECT jsonb_agg(jsonb_build_object('name',i.inn_en,'amount',pi.amount) ORDER BY i.inn_en) FROM momken.drug_product_ingredients pi JOIN momken.drug_ingredients i ON i.id=pi.ingredient_id WHERE pi.product_id=p.id),'[]'::jsonb)::text FROM momken.drug_products p LEFT JOIN momken.drug_manufacturers m ON m.id=p.manufacturer_id LEFT JOIN momken.drug_reference_sources rs ON rs.id=p.source_id`

func scanProduct(row interface{ Scan(...any) error }) (Product, error) {
	var p Product
	var raw string
	err := row.Scan(&p.ID, &p.BrandNameEN, &p.BrandNameAR, &p.GenericNameEN, &p.GenericNameAR, &p.DosageForm, &p.Route, &p.Strength, &p.StrengthNormalized, &p.ManufacturerEN, &p.ManufacturerAR, &p.PrescriptionStatus, &p.DescriptionEN, &p.DescriptionAR, &p.UsageEN, &p.UsageAR, &p.WarningsEN, &p.WarningsAR, &p.SourceName, &p.SourceReference, &p.VerifiedAt, &p.TrustedSource, &raw)
	if err == nil {
		err = json.Unmarshal([]byte(raw), &p.Ingredients)
	}
	return p, err
}
func (s SQLStore) Search(ctx context.Context, q string, limit int) ([]Product, error) {
	rows, err := s.DB.QueryContext(ctx, productSelect+` WHERE p.verified_at IS NOT NULL AND COALESCE(rs.active,FALSE)=TRUE AND rs.reviewed_at IS NOT NULL AND rs.trust_level IN ('national_regulator','government','recognized_reference') AND (p.brand_name_en ILIKE '%'||$1||'%' OR p.brand_name_ar ILIKE '%'||$1||'%' OR p.generic_name_en ILIKE '%'||$1||'%' OR p.generic_name_ar ILIKE '%'||$1||'%' OR EXISTS(SELECT 1 FROM momken.drug_product_ingredients pi JOIN momken.drug_ingredients i ON i.id=pi.ingredient_id WHERE pi.product_id=p.id AND (i.inn_en ILIKE '%'||$1||'%' OR i.inn_ar ILIKE '%'||$1||'%'))) ORDER BY (p.verified_at IS NOT NULL) DESC, p.brand_name_en LIMIT $2`, q, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Product{}
	for rows.Next() {
		v, e := scanProduct(rows)
		if e != nil {
			return nil, e
		}
		out = append(out, v)
	}
	return out, rows.Err()
}
func (s SQLStore) ByBarcode(ctx context.Context, code string) (Product, error) {
	return scanProduct(s.DB.QueryRowContext(ctx, productSelect+` JOIN momken.drug_packages dp ON dp.product_id=p.id WHERE p.verified_at IS NOT NULL AND COALESCE(rs.active,FALSE)=TRUE AND rs.reviewed_at IS NOT NULL AND rs.trust_level IN ('national_regulator','government','recognized_reference') AND dp.barcode=$1`, code))
}
func (s SQLStore) Alternatives(ctx context.Context, id string, limit int) ([]Product, error) {
	base, err := scanProduct(s.DB.QueryRowContext(ctx, productSelect+` WHERE p.id::text=$1`, id))
	if err != nil {
		return nil, err
	}
	if base.VerifiedAt == nil || !trustedReference(base.SourceReference) {
		return []Product{}, nil
	}
	rows, err := s.DB.QueryContext(ctx, productSelect+` WHERE p.id<>$1::uuid AND p.verified_at IS NOT NULL AND p.source_name<>'' AND p.source_id IS NOT NULL AND EXISTS(SELECT 1 FROM momken.drug_reference_sources rs WHERE rs.id=p.source_id AND rs.active=TRUE AND rs.reviewed_at IS NOT NULL AND rs.trust_level IN ('national_regulator','government','recognized_reference')) AND p.source_reference LIKE 'https://%' AND p.dosage_form=$2 AND p.route=$3 AND p.strength_normalized=$4 AND EXISTS(SELECT 1 FROM momken.drug_product_ingredients x WHERE x.product_id=p.id) AND (SELECT count(*) FROM momken.drug_product_ingredients x WHERE x.product_id=p.id)=(SELECT count(*) FROM momken.drug_product_ingredients x WHERE x.product_id=$1::uuid) AND NOT EXISTS(SELECT 1 FROM momken.drug_product_ingredients x WHERE x.product_id=p.id AND NOT EXISTS(SELECT 1 FROM momken.drug_product_ingredients y WHERE y.product_id=$1::uuid AND y.ingredient_id=x.ingredient_id AND lower(trim(y.amount))=lower(trim(x.amount)))) ORDER BY p.brand_name_en LIMIT $5`, id, base.DosageForm, base.Route, base.StrengthNormalized, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []Product{}
	for rows.Next() {
		v, e := scanProduct(rows)
		if e != nil {
			return nil, e
		}
		if IsEquivalent(base, v) {
			out = append(out, v)
		}
	}
	return out, rows.Err()
}

func validBarcode(code string) bool {
	if len(code) != 8 && len(code) != 12 && len(code) != 13 && len(code) != 14 {
		return false
	}
	var sum int
	weight := 3
	for i := len(code) - 2; i >= 0; i-- {
		if code[i] < '0' || code[i] > '9' {
			return false
		}
		sum += int(code[i]-'0') * weight
		if weight == 3 {
			weight = 1
		} else {
			weight = 3
		}
	}
	last := code[len(code)-1]
	if last < '0' || last > '9' {
		return false
	}
	return int(last-'0') == (10-sum%10)%10
}

type Handler struct{ Store Store }

func (h Handler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	if r.Method != http.MethodGet {
		w.Header().Set("Allow", "GET")
		http.Error(w, `{"error":"method_not_allowed"}`, 405)
		return
	}
	var out any
	var err error
	switch {
	case r.URL.Path == "/v1/drugs/search":
		q := strings.TrimSpace(r.URL.Query().Get("q"))
		if len(q) < 2 || len(q) > 100 {
			http.Error(w, `{"error":"query_must_be_2_to_100_characters"}`, 400)
			return
		}
		out, err = h.Store.Search(r.Context(), q, 30)
	case strings.HasPrefix(r.URL.Path, "/v1/drugs/barcode/"):
		code := strings.TrimPrefix(r.URL.Path, "/v1/drugs/barcode/")
		if !validBarcode(code) {
			http.Error(w, `{"error":"invalid_barcode"}`, 400)
			return
		}
		out, err = h.Store.ByBarcode(r.Context(), code)
		if errors.Is(err, sql.ErrNoRows) {
			http.Error(w, `{"error":"barcode_not_found"}`, 404)
			return
		}
	case strings.HasPrefix(r.URL.Path, "/v1/drugs/") && strings.HasSuffix(r.URL.Path, "/alternatives"):
		id := strings.TrimSuffix(strings.TrimPrefix(r.URL.Path, "/v1/drugs/"), "/alternatives")
		if len(id) != 36 {
			http.Error(w, `{"error":"invalid_product_id"}`, 400)
			return
		}
		out, err = h.Store.Alternatives(r.Context(), id, 20)
	default:
		http.NotFound(w, r)
		return
	}
	if err != nil {
		http.Error(w, `{"error":"drug_catalog_unavailable"}`, 500)
		return
	}
	_ = json.NewEncoder(w).Encode(out)
}
