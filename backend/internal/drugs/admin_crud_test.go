package drugs

import (
	"encoding/json"
	"strings"
	"testing"
	"time"
)

func TestParseCreateAdminUser(t *testing.T) {
	got, err := parseCreateAdminUser([]byte(`{"phone":" +967771234567 ","full_name":"  Test Patient  "}`))
	if err != nil {
		t.Fatal(err)
	}
	if got.Phone != "+967771234567" || got.FullName != "Test Patient" || len(got.Roles) != 1 || got.Roles[0] != "patient" {
		t.Fatalf("unexpected normalized user: %#v", got)
	}
}

func TestParseCreateAdminUserRejectsInvalidPayloads(t *testing.T) {
	tooLongName, _ := json.Marshal(map[string]string{"phone": "+967771234567", "full_name": strings.Repeat("x", 201)})
	for _, body := range []string{
		`{"phone":"967771234567"}`,
		string(tooLongName),
		`{"phone":"+967771234567","roles":[]}`,
		`{"phone":"+967771234567","roles":["root"]}`,
		`{"phone":"+967771234567","unexpected":true}`,
		`{"phone":"+967771234567"} {}`,
	} {
		if _, err := parseCreateAdminUser([]byte(body)); err == nil {
			t.Errorf("expected rejection for %s", body)
		}
	}
}

func TestParseUpdateAdminPatient(t *testing.T) {
	got, err := parseUpdateAdminPatient([]byte(`{"full_name":"  Patient Name ","date_of_birth":"2000-01-02","sex":"female","blood_type":" O+ "}`))
	if err != nil {
		t.Fatal(err)
	}
	if got.FullName != "Patient Name" || got.DateOfBirth != "2000-01-02" || got.Sex != "female" || got.BloodType != "O+" {
		t.Fatalf("unexpected normalized profile: %#v", got)
	}
}

func TestParseUpdateAdminPatientRejectsInvalidValues(t *testing.T) {
	future := time.Now().UTC().Add(48 * time.Hour).Format("2006-01-02")
	for _, body := range []string{
		`{"full_name":" "}`,
		`{"full_name":"Patient","date_of_birth":"02-01-2000"}`,
		`{"full_name":"Patient","date_of_birth":"` + future + `"}`,
		`{"full_name":"Patient","sex":"unknown"}`,
		string(mustJSON(map[string]string{"full_name": "Patient", "blood_type": strings.Repeat("A", 21)})),
		`{"full_name":"Patient","unknown":true}`,
	} {
		if _, err := parseUpdateAdminPatient([]byte(body)); err == nil {
			t.Errorf("expected rejection for %s", body)
		}
	}
}

func mustJSON(value any) []byte {
	encoded, err := json.Marshal(value)
	if err != nil {
		panic(err)
	}
	return encoded
}
