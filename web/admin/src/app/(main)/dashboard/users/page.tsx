"use client";
import { useCallback, useEffect, useState } from "react";

import { RefreshCw, ShieldCheck, UserRoundCheck, UserRoundX } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { api } from "@/lib/momken/api";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type User = { id: string; phone: string; status: string; created_at: string; full_name: string; roles: string[] };
export default function UsersPage() {
  const { isArabic } = useMomkenLocale();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [items, setItems] = useState<User[]>([]);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState("");
  const [roleDrafts, setRoleDrafts] = useState<Record<string, string[]>>({});
  const load = useCallback(async () => {
    try {
      setItems(await api<User[]>("/v1/admin/users"));
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load users");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  async function change(u: User, status: "active" | "suspended") {
    if (!window.confirm(`${status === "suspended" ? "Suspend" : "Reactivate"} ${u.phone}?`)) return;
    setBusy(u.id);
    try {
      await api(`/v1/admin/users/${u.id}/status`, { method: "PATCH", body: JSON.stringify({ status }) });
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Update failed");
    } finally {
      setBusy("");
    }
  }
  async function saveRoles(u: User) {
    const roles = roleDrafts[u.id] ?? u.roles;
    if (roles.length === 0) {
      setError("Each account must retain at least one role.");
      return;
    }
    if (!window.confirm(`Save access roles for ${u.phone}?`)) return;
    setBusy(u.id);
    try {
      await api(`/v1/admin/users/${u.id}/roles`, { method: "PATCH", body: JSON.stringify({ roles }) });
      setRoleDrafts((current) => {
        const next = { ...current };
        delete next[u.id];
        return next;
      });
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Role update failed");
    } finally {
      setBusy("");
    }
  }
  const filtered = items.filter((u) =>
    `${u.phone} ${u.full_name} ${u.roles.join(" ")}`.toLowerCase().includes(query.toLowerCase()),
  );
  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-muted-foreground text-sm">{tx("Platform", "المنصة")}</p>
        <h1 className="mt-1 text-2xl font-semibold">{tx("Users & access", "المستخدمون والصلاحيات")}</h1>
        <p className="text-muted-foreground mt-1 text-sm">
          {tx(
            "Review platform accounts and suspend or reactivate access. Roles are displayed as granted by the backend.",
            "مراجعة حسابات المنصة وتعليق الوصول أو إعادة تفعيله. تُعرض الأدوار كما يمنحها الخادم.",
          )}
        </p>
      </div>
      {error && (
        <p role="alert" className="text-destructive text-sm">
          {error}
        </p>
      )}
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>{tx("Accounts", "الحسابات")}</CardTitle>
              <CardDescription>
                {items.length} {tx("accounts · newest first", "حسابات · الأحدث أولاً")}
              </CardDescription>
            </div>
            <Button variant="outline" onClick={load}>
              <RefreshCw className="me-2 size-4" />
              {tx("Refresh", "تحديث")}
            </Button>
          </div>
          <Input
            placeholder={tx("Search phone, name or role…", "ابحث برقم الهاتف أو الاسم أو الدور…")}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </CardHeader>
        <CardContent className="space-y-2">
          {filtered.map((u) => (
            <div
              key={u.id}
              className="flex flex-col gap-3 rounded-lg border p-3 md:flex-row md:items-center md:justify-between"
            >
              <div className="min-w-0">
                <p className="font-medium">{u.full_name || tx("Unnamed account", "حساب بدون اسم")}</p>
                <p className="text-muted-foreground text-sm">{u.phone}</p>
                <div className="mt-2 flex flex-wrap gap-1">
                  <Badge variant={u.status === "active" ? "default" : "destructive"}>{u.status}</Badge>
                  {(roleDrafts[u.id] ?? u.roles).map((r) => (
                    <Badge variant="outline" key={r}>
                      {r}
                    </Badge>
                  ))}
                </div>
                <details className="mt-3">
                  <summary className="cursor-pointer text-sm font-medium">
                    {tx("Manage roles", "إدارة الأدوار")}
                  </summary>
                  <div className="mt-2 flex flex-wrap gap-x-4 gap-y-2">
                    {["patient", "caregiver", "clinician", "provider_admin", "platform_admin"].map((role) => {
                      const selected = roleDrafts[u.id] ?? u.roles;
                      return (
                        <label key={role} className="flex items-center gap-2 text-xs">
                          <input
                            type="checkbox"
                            checked={selected.includes(role)}
                            disabled={busy === u.id}
                            onChange={(event) =>
                              setRoleDrafts((current) => ({
                                ...current,
                                [u.id]: event.target.checked
                                  ? [...selected, role]
                                  : selected.filter((item) => item !== role),
                              }))
                            }
                          />
                          {role}
                        </label>
                      );
                    })}
                  </div>
                  <Button
                    className="mt-3"
                    size="sm"
                    variant="secondary"
                    disabled={busy === u.id || !roleDrafts[u.id] || roleDrafts[u.id].length === 0}
                    onClick={() => saveRoles(u)}
                  >
                    <ShieldCheck className="me-2 size-4" /> {tx("Save roles", "حفظ الأدوار")}
                  </Button>
                </details>
                <p className="text-muted-foreground mt-1 text-xs">
                  {tx("Joined", "تاريخ الانضمام")} {new Date(u.created_at).toLocaleDateString()}
                </p>
              </div>
              <div>
                {u.status === "active" ? (
                  <Button
                    size="sm"
                    variant="destructive"
                    disabled={busy === u.id}
                    onClick={() => change(u, "suspended")}
                  >
                    <UserRoundX className="me-2 size-4" />
                    {tx("Suspend", "تعليق")}
                  </Button>
                ) : null}
                {u.status === "suspended" && (
                  <Button size="sm" disabled={busy === u.id} onClick={() => change(u, "active")}>
                    <UserRoundCheck className="me-2 size-4" />
                    {tx("Reactivate", "إعادة التفعيل")}
                  </Button>
                )}
              </div>
            </div>
          ))}
          {!filtered.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("No matching accounts.", "لا توجد حسابات مطابقة.")}
            </p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
