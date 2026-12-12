package drugs

import "testing"

func TestValidBarcodeRequiresGTINLengthAndCheckDigit(t *testing.T) {
	cases := []struct {
		code string
		want bool
	}{
		{"96385074", true},
		{"036000291452", true},
		{"4006381333931", true},
		{"10012345000017", true},
		{"1234567", false},
		{"123456789", false},
		{"12345678901", false},
		{"123456789012345", false},
		{"4006381333932", false},
		{"036000291453", false},
		{"96385075", false},
		{"40063813339a1", false},
	}
	for _, tc := range cases {
		t.Run(tc.code, func(t *testing.T) {
			if got := validBarcode(tc.code); got != tc.want {
				t.Fatalf("validBarcode(%q)=%v, want %v", tc.code, got, tc.want)
			}
		})
	}
}
