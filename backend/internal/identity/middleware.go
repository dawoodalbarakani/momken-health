package identity

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"net/http"
	"strings"
	"time"
)

type AuthenticatedUser struct {
	ID    string
	Roles []string
}
type contextKey struct{}

func WithAuthenticatedUser(ctx context.Context, user AuthenticatedUser) context.Context {
	return context.WithValue(ctx, contextKey{}, user)
}

func UserFromContext(ctx context.Context) (AuthenticatedUser, bool) {
	u, ok := ctx.Value(contextKey{}).(AuthenticatedUser)
	return u, ok
}
func (s Store) Authenticate(ctx context.Context, token string, now time.Time) (AuthenticatedUser, error) {
	sum := sha256.Sum256([]byte(token))
	hash := hex.EncodeToString(sum[:])
	var user AuthenticatedUser
	err := s.DB.QueryRowContext(ctx, `SELECT u.id::text FROM momken.sessions s JOIN momken.users u ON u.id=s.user_id WHERE s.token_hash=$1 AND s.revoked_at IS NULL AND s.expires_at>$2 AND u.status='active'`, hash, now).Scan(&user.ID)
	if err != nil {
		return AuthenticatedUser{}, err
	}
	rows, err := s.DB.QueryContext(ctx, `SELECT role FROM momken.user_roles WHERE user_id=$1 ORDER BY role`, user.ID)
	if err != nil {
		return AuthenticatedUser{}, err
	}
	defer rows.Close()
	for rows.Next() {
		var role string
		if err := rows.Scan(&role); err != nil {
			return AuthenticatedUser{}, err
		}
		user.Roles = append(user.Roles, role)
	}
	return user, rows.Err()
}
func RequireSession(store Store, next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		header := r.Header.Get("Authorization")
		parts := strings.SplitN(header, " ", 2)
		if len(parts) != 2 || !strings.EqualFold(parts[0], "Bearer") || strings.TrimSpace(parts[1]) == "" {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		user, err := store.Authenticate(r.Context(), strings.TrimSpace(parts[1]), time.Now().UTC())
		if err != nil {
			writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
			return
		}
		next.ServeHTTP(w, r.WithContext(context.WithValue(r.Context(), contextKey{}, user)))
	})
}
func RequireRoles(roles ...string) func(http.Handler) http.Handler {
	allowed := map[string]bool{}
	for _, r := range roles {
		allowed[r] = true
	}
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			user, ok := UserFromContext(r.Context())
			if !ok {
				writeJSON(w, 401, map[string]string{"error": "unauthorized"})
				return
			}
			for _, role := range user.Roles {
				if allowed[role] {
					next.ServeHTTP(w, r)
					return
				}
			}
			writeJSON(w, 403, map[string]string{"error": "forbidden"})
		})
	}
}

type LogoutHandler struct {
	Store interface {
		RevokeSession(context.Context, string, time.Time) error
	}
}

func (h LogoutHandler) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, 405, map[string]string{"error": "method_not_allowed"})
		return
	}
	parts := strings.SplitN(r.Header.Get("Authorization"), " ", 2)
	if len(parts) != 2 || !strings.EqualFold(parts[0], "Bearer") {
		writeJSON(w, 401, map[string]string{"error": "unauthorized"})
		return
	}
	sum := sha256.Sum256([]byte(strings.TrimSpace(parts[1])))
	if err := h.Store.RevokeSession(r.Context(), hex.EncodeToString(sum[:]), time.Now().UTC()); err != nil {
		writeJSON(w, 500, map[string]string{"error": "logout_failed"})
		return
	}
	writeJSON(w, 200, map[string]string{"status": "signed_out"})
}

// RequireAdminOrDemoReadOnly permits demo identities to read only the overview endpoint.
func RequireAdminOrDemoReadOnly(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		user, ok := UserFromContext(r.Context())
		if !ok {
			writeJSON(w, 401, map[string]string{"error": "unauthorized"})
			return
		}
		admin, demo := false, false
		for _, role := range user.Roles {
			if role == "platform_admin" {
				admin = true
			}
			if role == "demo_agent" {
				demo = true
			}
		}
		if admin {
			next.ServeHTTP(w, r)
			return
		}
		if demo && r.Method == http.MethodGet && r.URL.Path == "/v1/admin/overview" {
			next.ServeHTTP(w, r)
			return
		}
		writeJSON(w, 403, map[string]string{"error": "forbidden"})
	})
}

// RequireAdminOrDemoDevelopment allows demo_agent read-only admin API access in development.
func RequireAdminOrDemoDevelopment(development bool) func(http.Handler) http.Handler {
	return func(next http.Handler) http.Handler {
		return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
			user, ok := UserFromContext(r.Context())
			if !ok {
				writeJSON(w, 401, map[string]string{"error": "unauthorized"})
				return
			}
			if containsIdentityRole(user.Roles, "platform_admin") {
				next.ServeHTTP(w, r)
				return
			}
			if containsIdentityRole(user.Roles, "demo_agent") && r.Method == http.MethodGet {
				if development || r.URL.Path == "/v1/admin/overview" {
					next.ServeHTTP(w, r)
					return
				}
			}
			writeJSON(w, 403, map[string]string{"error": "forbidden"})
		})
	}
}
func containsIdentityRole(roles []string, target string) bool {
	for _, role := range roles {
		if role == target {
			return true
		}
	}
	return false
}
