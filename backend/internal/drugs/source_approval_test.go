package drugs

import (
	"encoding/json"
	"testing"
)

func TestParseSourceApprovalRequiresHTTPSAndSubstantiveEvidence(t *testing.T) {
	cases := []struct {
		name  string
		input sourceApproval
		valid bool
	}{
		{"valid", sourceApproval{EvidenceURL: "https://regulator.example/official-register", Notes: "Verified against the regulator's current official public register."}, true},
		{"http", sourceApproval{EvidenceURL: "http://regulator.example/register", Notes: "Verified against the official register."}, false},
		{"missing notes", sourceApproval{EvidenceURL: "https://regulator.example/register"}, false},
		{"missing host", sourceApproval{EvidenceURL: "https:////", Notes: "Verified against the official register."}, false},
	}
	for _, tc := range cases {
		t.Run(tc.name, func(t *testing.T) {
			raw, _ := json.Marshal(tc.input)
			_, err := parseSourceApproval(raw)
			if (err == nil) != tc.valid {
				t.Fatalf("valid=%v err=%v", tc.valid, err)
			}
		})
	}
}
