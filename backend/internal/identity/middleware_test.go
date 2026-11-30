package identity

import (
	"context"
	"net/http"
	"net/http/httptest"
	"testing"
)

func TestUserFromContextRequiresAuthenticatedContext(t *testing.T) {
	if _, ok := UserFromContext(context.Background()); ok {
		t.Fatal("anonymous context returned a user")
	}
	ctx := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "u1", Roles: []string{"patient"}})
	u, ok := UserFromContext(ctx)
	if !ok || u.ID != "u1" {
		t.Fatalf("unexpected user: %+v", u)
	}
}
func TestRequireSessionRejectsMissingBearerToken(t *testing.T) {
	h := RequireSession(Store{}, http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(204) }))
	w := httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/v1/me", nil))
	if w.Code != 401 {
		t.Fatalf("status=%d", w.Code)
	}
}
func TestRequireRolesRejectsAnonymousAndWrongRole(t *testing.T) {
	h := RequireRoles("platform_admin")(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(204) }))
	w := httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/admin", nil))
	if w.Code != 401 {
		t.Fatalf("anonymous status=%d", w.Code)
	}
	ctx := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "u1", Roles: []string{"patient"}})
	w = httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/admin", nil).WithContext(ctx))
	if w.Code != 403 {
		t.Fatalf("wrong-role status=%d", w.Code)
	}
}
func TestDemoAgentCanOnlyReadOverview(t *testing.T) {
	next := http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(204) })
	h := RequireAdminOrDemoReadOnly(next)
	ctx := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "agent", Roles: []string{"demo_agent"}})
	w := httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/v1/admin/overview", nil).WithContext(ctx))
	if w.Code != 204 {
		t.Fatalf("overview status=%d", w.Code)
	}
	w = httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodGet, "/v1/admin/users", nil).WithContext(ctx))
	if w.Code != 403 {
		t.Fatalf("users status=%d", w.Code)
	}
	w = httptest.NewRecorder()
	h.ServeHTTP(w, httptest.NewRequest(http.MethodPatch, "/v1/admin/users/1/status", nil).WithContext(ctx))
	if w.Code != 403 {
		t.Fatalf("mutation status=%d", w.Code)
	}
}
