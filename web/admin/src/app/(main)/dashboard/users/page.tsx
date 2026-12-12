"use client";
import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";

import {
  ChevronLeft,
  ChevronRight,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  UserRoundCheck,
  UserRoundX,
} from "lucide-react";

import { DataTable, type DataTableColumnDef } from "@/components/data-table";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { api } from "@/lib/momken/api";
import { normalizeListResponse } from "@/lib/momken/list-response";
import { useDemoAgent } from "@/lib/momken/use-demo-agent";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type User = { id: string; phone: string; status: string; created_at: string; full_name: string; roles: string[] };
const PAGE_SIZE = 50;
export default function UsersPage() {
  const { isArabic } = useMomkenLocale();
  const demoAgent = useDemoAgent();
  const tx = useCallback((en: string, ar: string) => (isArabic ? ar : en), [isArabic]);
  const [items, setItems] = useState<User[]>([]);
  const [searchTerm, setSearchTerm] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState("");
  const [roleDrafts, setRoleDrafts] = useState<Record<string, string[]>>({});
  const [createOpen, setCreateOpen] = useState(false);
  const [createPhone, setCreatePhone] = useState("");
  const [createName, setCreateName] = useState("");
  const [createRoles, setCreateRoles] = useState<string[]>(["patient"]);
  const [creating, setCreating] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ page: String(page), page_size: String(PAGE_SIZE) });
      if (query.trim()) params.set("q", query.trim());
      const response = await api<unknown>(`/v1/admin/users?${params.toString()}`);
      const result = normalizeListResponse<User>(response, PAGE_SIZE);
      setItems(result.items);
      setTotal(result.total);
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load users");
    } finally {
      setLoading(false);
    }
  }, [page, query]);
  useEffect(() => {
    void load();
  }, [load]);
  async function createUser(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCreating(true);
    setError("");
    try {
      await api("/v1/admin/users", {
        method: "POST",
        body: JSON.stringify({ phone: createPhone.trim(), full_name: createName.trim(), roles: createRoles }),
      });
      setCreateOpen(false);
      setCreatePhone("");
      setCreateName("");
      setCreateRoles(["patient"]);
      setPage(1);
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to create account");
    } finally {
      setCreating(false);
    }
  }
  const change = useCallback(
    async (u: User, status: "active" | "suspended") => {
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
    },
    [load],
  );
  const saveRoles = useCallback(
    async (u: User) => {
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
    },
    [load, roleDrafts],
  );
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const columns = useMemo<DataTableColumnDef<User>[]>(
    () => [
      {
        accessorKey: "full_name",
        header: tx("Account", "الحساب"),
        cell: ({ row }) => (
          <div className="min-w-0">
            <p className="font-medium">{row.original.full_name || tx("Unnamed account", "حساب بدون اسم")}</p>
            <p className="text-muted-foreground text-xs">{row.original.phone}</p>
          </div>
        ),
      },
      {
        accessorKey: "status",
        header: tx("Status", "الحالة"),
        cell: ({ row }) => (
          <Badge variant={row.original.status === "active" ? "default" : "destructive"}>{row.original.status}</Badge>
        ),
      },
      {
        accessorFn: (user) => user.roles.join(" "),
        id: "roles",
        header: tx("Access roles", "أدوار الوصول"),
        enableSorting: false,
        cell: ({ row }) => {
          const user = row.original;
          const selected = roleDrafts[user.id] ?? user.roles;
          return (
            <div className="min-w-0 space-y-2">
              <div className="flex flex-wrap gap-1">
                {selected.map((role) => (
                  <Badge variant="outline" key={role}>
                    {role}
                  </Badge>
                ))}
              </div>
              {!demoAgent && (
                <details>
                  <summary className="min-h-9 cursor-pointer py-2 text-xs font-medium">
                    {tx("Manage roles", "إدارة الأدوار")}
                  </summary>
                  <div className="flex flex-wrap gap-x-3 gap-y-2">
                    {["patient", "caregiver", "clinician", "provider_admin", "platform_admin"].map((role) => (
                      <label key={role} className="flex items-center gap-2 text-xs">
                        <input
                          type="checkbox"
                          checked={selected.includes(role)}
                          disabled={busy === user.id}
                          onChange={(event) =>
                            setRoleDrafts((current) => ({
                              ...current,
                              [user.id]: event.target.checked
                                ? [...selected, role]
                                : selected.filter((item) => item !== role),
                            }))
                          }
                        />
                        {role}
                      </label>
                    ))}
                  </div>
                  <Button
                    className="mt-2"
                    size="sm"
                    variant="secondary"
                    disabled={busy === user.id || !roleDrafts[user.id] || roleDrafts[user.id].length === 0}
                    onClick={() => void saveRoles(user)}
                  >
                    <ShieldCheck className="me-2 size-4" /> {tx("Save roles", "حفظ الأدوار")}
                  </Button>
                </details>
              )}
            </div>
          );
        },
      },
      {
        accessorKey: "created_at",
        header: tx("Joined", "تاريخ الانضمام"),
        cell: ({ row }) => new Date(row.original.created_at).toLocaleDateString(),
      },
      {
        id: "actions",
        header: tx("Actions", "الإجراءات"),
        enableSorting: false,
        cell: ({ row }) => {
          const user = row.original;
          if (demoAgent) return <span className="text-muted-foreground">—</span>;
          if (user.status === "active")
            return (
              <Button
                size="sm"
                variant="destructive"
                disabled={busy === user.id}
                onClick={() => void change(user, "suspended")}
              >
                <UserRoundX className="me-2 size-4" />
                {tx("Suspend", "تعليق")}
              </Button>
            );
          if (user.status === "suspended")
            return (
              <Button size="sm" disabled={busy === user.id} onClick={() => void change(user, "active")}>
                <UserRoundCheck className="me-2 size-4" />
                {tx("Reactivate", "إعادة التفعيل")}
              </Button>
            );
          return <span className="text-muted-foreground">—</span>;
        },
      },
    ],
    [busy, change, demoAgent, roleDrafts, saveRoles, tx],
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
      {!demoAgent && (
        <Dialog open={createOpen} onOpenChange={setCreateOpen}>
          <DialogContent className="sm:max-w-lg">
            <DialogHeader>
              <DialogTitle>{tx("Create user account", "إنشاء حساب مستخدم")}</DialogTitle>
              <DialogDescription>
                {tx(
                  "The user signs in with a one-time code sent to this phone number. No password is created.",
                  "يسجل المستخدم الدخول برمز تحقق لمرة واحدة يُرسل إلى رقم الهاتف. لا يتم إنشاء كلمة مرور.",
                )}
              </DialogDescription>
            </DialogHeader>
            <form className="space-y-4" onSubmit={createUser}>
              <div className="block space-y-1 text-sm">
                <label htmlFor="new-user-phone">{tx("Phone number (E.164)", "رقم الهاتف بالصيغة الدولية")}</label>
                <Input
                  id="new-user-phone"
                  required
                  type="tel"
                  placeholder="+9677XXXXXXXX"
                  value={createPhone}
                  onChange={(event) => setCreatePhone(event.target.value)}
                />
              </div>
              <div className="block space-y-1 text-sm">
                <label htmlFor="new-user-name">{tx("Full name (optional)", "الاسم الكامل (اختياري)")}</label>
                <Input
                  id="new-user-name"
                  maxLength={200}
                  value={createName}
                  onChange={(event) => setCreateName(event.target.value)}
                />
              </div>
              <fieldset className="space-y-2">
                <legend className="text-sm font-medium">{tx("Access roles", "أدوار الوصول")}</legend>
                <div className="grid grid-cols-2 gap-2">
                  {["patient", "caregiver", "clinician", "provider_admin", "platform_admin"].map((role) => (
                    <label key={role} className="flex items-center gap-2 text-sm">
                      <input
                        type="checkbox"
                        checked={createRoles.includes(role)}
                        onChange={(event) =>
                          setCreateRoles((current) =>
                            event.target.checked ? [...current, role] : current.filter((item) => item !== role),
                          )
                        }
                      />
                      {role}
                    </label>
                  ))}
                </div>
              </fieldset>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setCreateOpen(false)}>
                  {tx("Cancel", "إلغاء")}
                </Button>
                <Button type="submit" disabled={creating || !createPhone.trim() || createRoles.length === 0}>
                  {creating ? tx("Creating…", "جارٍ الإنشاء…") : tx("Create account", "إنشاء الحساب")}
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        </Dialog>
      )}
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <CardTitle>{tx("Accounts", "الحسابات")}</CardTitle>
              <CardDescription>
                {total.toLocaleString()} {tx("accounts · newest first", "حسابات · الأحدث أولاً")}
              </CardDescription>
            </div>
            <div className="flex gap-2">
              {!demoAgent && (
                <Button onClick={() => setCreateOpen(true)}>
                  <Plus className="me-2 size-4" /> {tx("Add user", "إضافة مستخدم")}
                </Button>
              )}
              <Button variant="outline" onClick={() => void load()} disabled={loading}>
                <RefreshCw className="me-2 size-4" />
                {tx("Refresh", "تحديث")}
              </Button>
            </div>
          </div>
          <div className="flex flex-col gap-2 sm:flex-row">
            <Input
              placeholder={tx("Search phone, name or role…", "ابحث برقم الهاتف أو الاسم أو الدور…")}
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") {
                  setPage(1);
                  setQuery(searchTerm);
                }
              }}
            />
            <Button
              variant="secondary"
              onClick={() => {
                setPage(1);
                setQuery(searchTerm);
              }}
              disabled={loading}
            >
              <Search className="me-2 size-4" /> {tx("Search", "بحث")}
            </Button>
          </div>
        </CardHeader>
        <CardContent className="space-y-2">
          <DataTable
            columns={columns}
            data={items}
            loading={loading}
            sortByLabel={tx("Sort by", "فرز حسب")}
            sortByPlaceholder={tx("Sort by…", "فرز حسب…")}
            sortAscendingLabel={tx("Sort ascending", "ترتيب تصاعدي")}
            sortDescendingLabel={tx("Sort descending", "ترتيب تنازلي")}
            loadingMessage={tx("Loading accounts…", "جارٍ تحميل الحسابات…")}
            emptyMessage={tx("No matching accounts.", "لا توجد حسابات مطابقة.")}
          />
          <div className="flex flex-wrap items-center justify-between gap-3 border-t pt-4">
            <p className="text-muted-foreground text-xs tabular-nums">
              {tx("Page", "الصفحة")} {page} {tx("of", "من")} {pageCount} · {PAGE_SIZE} {tx("per page", "في الصفحة")}
            </p>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPage((v) => Math.max(1, v - 1))}
                disabled={page <= 1 || loading}
              >
                <ChevronLeft className="me-1 size-4" /> {tx("Previous", "السابق")}
              </Button>
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPage((v) => Math.min(pageCount, v + 1))}
                disabled={page >= pageCount || loading}
              >
                {tx("Next", "التالي")} <ChevronRight className="ms-1 size-4" />
              </Button>
            </div>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
