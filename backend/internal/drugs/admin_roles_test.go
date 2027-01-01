package drugs

import (
	"strings"
	"testing"
)

func TestParseAdminRolesAcceptsKnownRolesAndSorts(t *testing.T) {
	got, err := parseAdminRoles([]byte(`{"roles":["platform_admin","patient"]}`))
	if err != nil {
		t.Fatalf("parseAdminRoles returned error: %v", err)
	}
	if len(got) != 2 || got[0] != "patient" || got[1] != "platform_admin" {
		t.Fatalf("unexpected roles: %#v", got)
	}
}

func TestParseAdminRolesRejectsEmptyUnknownAndDuplicateRoles(t *testing.T) {
	for _, body := range []string{`{"roles":[]}`, `{"roles":["root"]}`, `{"roles":["patient","patient"]}`, `{}`, `not-json`} {
		if _, err := parseAdminRoles([]byte(body)); err == nil {
			t.Errorf("expected rejection for %s", body)
		}
	}
}

func TestSameAdminRolesIgnoresOrder(t *testing.T) {
	if !sameAdminRoles([]string{"patient", "platform_admin"}, []string{"platform_admin", "patient"}) {
		t.Fatal("same roles in different order should match")
	}
	if sameAdminRoles([]string{"patient"}, []string{"platform_admin"}) {
		t.Fatal("different roles must not match")
	}
}

func TestParseAdminRolesRejectsUnknownFieldsAndTrailingJSON(t *testing.T) {
	for _, body := range []string{
		`{"roles":["patient"],"is_admin":true}`,
		`{"roles":["patient"]} {"roles":["platform_admin"]}`,
		`{"roles":["patient"]} trailing`,
	} {
		if _, err := parseAdminRoles([]byte(body)); err == nil {
			t.Errorf("expected strict parser to reject %s", body)
		}
	}
}

func TestParseAdminUserStatusAcceptsOnlySupportedStatus(t *testing.T) {
	for _, status := range []string{"active", "suspended"} {
		got, err := parseAdminUserStatus([]byte(`{"status":"`+status+`"}`))
		if err != nil || got != status {
			t.Fatalf("status %q: got=%q err=%v", status, got, err)
		}
	}
	for _, body := range []string{
		`{"status":"deleted"}`,
		`{"status":"suspended","role":"platform_admin"}`,
		`{"status":"suspended"} {"status":"active"}`,
		`{"status":"suspended"} trailing`,
	} {
		if _, err := parseAdminUserStatus([]byte(body)); err == nil {
			t.Errorf("expected rejection for %s", body)
		}
	}
}

func TestParseSourceApprovalRejectsUnknownAndTrailingData(t *testing.T) {
	valid := `{"evidence_url":"https://example.org/source","verification_notes":"Verified against the official regulator publication and checked the source metadata."}`
	for _, body := range []string{
		strings.Replace(valid, `}`, `,"active":true}`, 1),
		valid + ` {"evidence_url":"https://evil.example"}`,
		valid + ` trailing`,
	} {
		if _, err := parseSourceApproval([]byte(body)); err == nil {
			t.Errorf("expected strict source approval rejection for %s", body)
		}
	}
}

func TestParseImportSubmissionRejectsUnknownAndTrailingData(t *testing.T) {
	valid := `{"source_id":"11111111-1111-4111-8111-111111111111","country_code":"YE","source_version":"2027-01","payload":{"products":[{"brand_name":"A","generic_name":"B","dosage_form":"tablet","route":"oral","strength":"10 mg","strength_normalized":"10mg","source_reference":"https://example.org/a","ingredients":[{"name":"B","amount":"10 mg"}],"packages":[]}]}}`
	for _, body := range []string{
		strings.Replace(valid, `,"country_code"`, `,"unexpected":true,"country_code"`, 1),
		valid + ` {"source_id":"22222222-2222-4222-8222-222222222222"}`,
		valid + ` trailing`,
	} {
		if _, _, err := parseImportSubmission([]byte(body)); err == nil {
			t.Errorf("expected strict import submission rejection for %s", body)
		}
	}
}
