package drugs

import "testing"

func TestParseImportBatchIDRequiresUUID(t *testing.T) {
	if _, err := parseImportBatchID("not-a-uuid"); err == nil {
		t.Fatal("expected malformed batch ID to be rejected")
	}
	got, err := parseImportBatchID("00000000-0000-4000-8000-000000000001")
	if err != nil || got != "00000000-0000-4000-8000-000000000001" {
		t.Fatalf("valid batch ID rejected: %q, %v", got, err)
	}
}
