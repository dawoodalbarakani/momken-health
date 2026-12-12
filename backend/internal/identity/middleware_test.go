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

func TestDemoAgentIsReadOnlyInDevelopmentAndProduction(t *testing.T) {
	next := http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(204) })
	demo := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "agent", Roles: []string{"demo_agent"}})
	admin := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "admin", Roles: []string{"platform_admin"}})

	for _, tc := range []struct {
		name        string
		development bool
		method      string
		path        string
		ctx         context.Context
		want        int
	}{
		{"demo can read users in development", true, http.MethodGet, "/v1/admin/users", demo, http.StatusNoContent},
		{"demo can read audit in development", true, http.MethodGet, "/v1/admin/audit", demo, http.StatusNoContent},
		{"demo cannot create users in development", true, http.MethodPost, "/v1/admin/users", demo, http.StatusForbidden},
		{"demo cannot update patients in development", true, http.MethodPatch, "/v1/admin/patients/123", demo, http.StatusForbidden},
		{"demo cannot delete in development", true, http.MethodDelete, "/v1/admin/users/123", demo, http.StatusForbidden},
		{"demo can read overview in production", false, http.MethodGet, "/v1/admin/overview", demo, http.StatusNoContent},
		{"demo cannot read users in production", false, http.MethodGet, "/v1/admin/users", demo, http.StatusForbidden},
		{"demo cannot mutate in production", false, http.MethodPost, "/v1/admin/users", demo, http.StatusForbidden},
		{"platform admin can mutate in production", false, http.MethodPost, "/v1/admin/users", admin, http.StatusNoContent},
	} {
		t.Run(tc.name, func(t *testing.T) {
			req := httptest.NewRequest(tc.method, tc.path, nil).WithContext(tc.ctx)
			w := httptest.NewRecorder()
			RequireAdminOrDemoDevelopment(tc.development)(next).ServeHTTP(w, req)
			if w.Code != tc.want {
				t.Fatalf("status=%d want=%d", w.Code, tc.want)
			}
		})
	}
}

func TestRequireAdminOrDemoDevelopmentScopesDemoAgent(t *testing.T) {
	next := http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) { w.WriteHeader(http.StatusNoContent) })
	demo := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "agent", Roles: []string{"demo_agent"}})
	admin := context.WithValue(context.Background(), contextKey{}, AuthenticatedUser{ID: "admin", Roles: []string{"platform_admin"}})

	for _, tc := range []struct {
		name        string
		development bool
		method      string
		path        string
		ctx         context.Context
		want        int
	}{
		{"demo write denied in dev", true, http.MethodPost, "/v1/admin/users", demo, http.StatusForbidden},
		{"demo overview only in production", false, http.MethodGet, "/v1/admin/overview", demo, http.StatusNoContent},
		{"demo mutation denied in production", false, http.MethodPost, "/v1/admin/users", demo, http.StatusForbidden},
		{"demo listing denied in production", false, http.MethodGet, "/v1/admin/users", demo, http.StatusForbidden},
		{"platform admin allowed in production", false, http.MethodPost, "/v1/admin/users", admin, http.StatusNoContent},
		{"anonymous denied", true, http.MethodGet, "/v1/admin/users", context.Background(), http.StatusUnauthorized},
	} {
		t.Run(tc.name, func(t *testing.T) {
			req := httptest.NewRequest(tc.method, tc.path, nil).WithContext(tc.ctx)
			w := httptest.NewRecorder()
			RequireAdminOrDemoDevelopment(tc.development)(next).ServeHTTP(w, req)
			if w.Code != tc.want {
				t.Fatalf("status=%d want=%d", w.Code, tc.want)
			}
		})
	}
}
