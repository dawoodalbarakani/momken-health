export type ApiError = Error & { status?: number };

export function getAdminToken() {
  if (typeof window === "undefined") return "";
  return window.sessionStorage.getItem("momken_admin_token") ?? "";
}

export function setAdminToken(token: string) {
  window.sessionStorage.setItem("momken_admin_token", token);
}

export function clearAdminToken() {
  window.sessionStorage.removeItem("momken_admin_token");
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getAdminToken();
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  if (init.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
  const response = await fetch(`/api/backend${path}`, { ...init, headers, cache: "no-store" });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(body.detail || body.error || `Request failed (${response.status})`) as ApiError;
    error.status = response.status;
    throw error;
  }
  return body as T;
}
