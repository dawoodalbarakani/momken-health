package drugs

import (
	"context"
	"database/sql"
	"encoding/json"
	"errors"
	"net/http/httptest"
	"testing"
)

type handlerStore struct {
	searchQuery string
	barcode string
	searchCalls int
	barcodeCalls int
	barcodeProduct Product
	barcodeErr error
}
func (s *handlerStore) Search(_ context.Context, q string, _ int) ([]Product, error) { s.searchCalls++; s.searchQuery=q; return []Product{}, nil }
func (s *handlerStore) ByBarcode(_ context.Context, code string) (Product, error) { s.barcodeCalls++; s.barcode=code; return s.barcodeProduct, s.barcodeErr }
func (s *handlerStore) Alternatives(context.Context, string, int) ([]Product, error) { return []Product{}, nil }

func TestHandlerRejectsInvalidBarcodeWithoutCatalogLookup(t *testing.T) {
 store:=&handlerStore{}; rec:=httptest.NewRecorder(); Handler{Store:store}.ServeHTTP(rec,httptest.NewRequest("GET","/v1/drugs/barcode/4006381333932",nil))
 if rec.Code!=400 { t.Fatalf("status=%d, want 400",rec.Code) }; if store.barcodeCalls!=0 { t.Fatalf("catalog lookup called %d times for invalid barcode",store.barcodeCalls) }
}
func TestHandlerLooksUpValidGTINAndReturnsProduct(t *testing.T) {
 store:=&handlerStore{barcodeProduct:Product{ID:"product-1",BrandNameEN:"Example"}}; rec:=httptest.NewRecorder(); Handler{Store:store}.ServeHTTP(rec,httptest.NewRequest("GET","/v1/drugs/barcode/4006381333931",nil))
 if rec.Code!=200 { t.Fatalf("status=%d body=%s, want 200",rec.Code,rec.Body.String()) }; if store.barcodeCalls!=1 || store.barcode!="4006381333931" { t.Fatalf("lookup=(%d,%q)",store.barcodeCalls,store.barcode) }
 var got Product; if err:=json.Unmarshal(rec.Body.Bytes(),&got); err!=nil { t.Fatal(err) }; if got.ID!="product-1" { t.Fatalf("product id=%q, want product-1",got.ID) }
}
func TestHandlerReturnsNotFoundForUnknownValidGTIN(t *testing.T) {
 store:=&handlerStore{barcodeErr:sql.ErrNoRows}; rec:=httptest.NewRecorder(); Handler{Store:store}.ServeHTTP(rec,httptest.NewRequest("GET","/v1/drugs/barcode/4006381333931",nil))
 if rec.Code!=404 { t.Fatalf("status=%d body=%s, want 404",rec.Code,rec.Body.String()) }
}
func TestHandlerTrimsDrugSearchQuery(t *testing.T) {
 store:=&handlerStore{}; rec:=httptest.NewRecorder(); Handler{Store:store}.ServeHTTP(rec,httptest.NewRequest("GET","/v1/drugs/search?q=%20paracetamol%20",nil))
 if rec.Code!=200 { t.Fatalf("status=%d body=%s, want 200",rec.Code,rec.Body.String()) }; if store.searchCalls!=1 || store.searchQuery!="paracetamol" { t.Fatalf("search=(%d,%q)",store.searchCalls,store.searchQuery) }
}
func TestHandlerReturnsCatalogErrorWhenLookupFails(t *testing.T) {
 store:=&handlerStore{barcodeErr:errors.New("database unavailable")}; rec:=httptest.NewRecorder(); Handler{Store:store}.ServeHTTP(rec,httptest.NewRequest("GET","/v1/drugs/barcode/4006381333931",nil))
 if rec.Code!=500 { t.Fatalf("status=%d, want 500",rec.Code) }
}
