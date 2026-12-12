package drugs

import (
	"net/url"
	"testing"
)

func TestParseAuditQueryDefaultsAndNormalizes(t *testing.T) {
	page, size, query, err := parseAuditQuery(url.Values{})
	if err != nil {
		t.Fatal(err)
	}
	if page != 1 || size != 50 || query != "" {
		t.Fatalf("got page=%d size=%d query=%q", page, size, query)
	}

	values := url.Values{"page": {"3"}, "page_size": {"25"}, "q": {"  user suspended  "}}
	page, size, query, err = parseAuditQuery(values)
	if err != nil {
		t.Fatal(err)
	}
	if page != 3 || size != 25 || query != "user suspended" {
		t.Fatalf("got page=%d size=%d query=%q", page, size, query)
	}
}

func TestParseAuditQueryRejectsInvalidBounds(t *testing.T) {
	for _, values := range []url.Values{
		{"page": {"0"}}, {"page": {"-1"}}, {"page": {"abc"}},
		{"page_size": {"0"}}, {"page_size": {"201"}}, {"page_size": {"nope"}},
		{"q": {string(make([]byte, 121))}},
	} {
		if _, _, _, err := parseAuditQuery(values); err == nil {
			t.Errorf("expected invalid query to be rejected: %#v", values)
		}
	}
}

func TestParseAdminListQuery(t *testing.T) {
	page, size, query, err := parseAdminListQuery(url.Values{"page": {"2"}, "page_size": {"25"}, "q": {"  ali  "}})
	if err != nil || page != 2 || size != 25 || query != "ali" {
		t.Fatalf("got %d %d %q %v", page, size, query, err)
	}
	page, size, query, err = parseAdminListQuery(url.Values{})
	if err != nil || page != 1 || size != 50 || query != "" {
		t.Fatalf("defaults %d %d %q %v", page, size, query, err)
	}
	for _, v := range []url.Values{{"page": {"0"}}, {"page_size": {"201"}}, {"q": {string(make([]byte, 121))}}} {
		if _, _, _, err := parseAdminListQuery(v); err == nil {
			t.Errorf("expected invalid query: %#v", v)
		}
	}
}
