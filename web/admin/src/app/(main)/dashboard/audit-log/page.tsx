"use client";

import { useCallback, useEffect, useMemo, useState } from "react";

import { ChevronLeft, ChevronRight, RefreshCw, Search } from "lucide-react";

import { DataTable, type DataTableColumnDef } from "@/components/data-table";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { api } from "@/lib/momken/api";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type Event = {
  id: string;
  action: string;
  resource_type: string;
  resource_id: string;
  actor_id: string;
  occurred_at: string;
};
type AuditResponse = { items: Event[]; total: number; page: number; page_size: number };
const PAGE_SIZE = 50;

export default function AuditLogPage() {
  const { isArabic } = useMomkenLocale();
  const tx = useCallback((en: string, ar: string) => (isArabic ? ar : en), [isArabic]);
  const [items, setItems] = useState<Event[]>([]);
  const [query, setQuery] = useState("");
  const [searchTerm, setSearchTerm] = useState("");
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ page: String(page), page_size: String(PAGE_SIZE) });
      if (query.trim()) params.set("q", query.trim());
      const result = await api<AuditResponse>(`/v1/admin/audit?${params.toString()}`);
      setItems(result.items);
      setTotal(result.total);
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load audit log");
    } finally {
      setLoading(false);
    }
  }, [page, query]);
  useEffect(() => {
    void load();
  }, [load]);
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const columns = useMemo<DataTableColumnDef<Event>[]>(
    () => [
      {
        accessorKey: "action",
        header: tx("Action", "الإجراء"),
        cell: ({ row }) => <span className="font-medium">{row.original.action.replaceAll("_", " ")}</span>,
      },
      {
        accessorKey: "resource_type",
        header: tx("Resource", "المورد"),
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            <Badge variant="outline">{row.original.resource_type}</Badge>
            {row.original.resource_id ? (
              <Badge variant="secondary" className="max-w-full truncate">
                {row.original.resource_id}
              </Badge>
            ) : null}
          </div>
        ),
      },
      {
        accessorKey: "actor_id",
        header: tx("Actor", "المنفذ"),
        cell: ({ row }) => (
          <span className="text-muted-foreground">{row.original.actor_id || tx("System", "النظام")}</span>
        ),
      },
      {
        accessorKey: "occurred_at",
        header: tx("Date & time", "التاريخ والوقت"),
        cell: ({ row }) => (
          <time className="text-muted-foreground text-xs">{new Date(row.original.occurred_at).toLocaleString()}</time>
        ),
      },
    ],
    [tx],
  );

  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-muted-foreground text-sm">{tx("Platform", "المنصة")}</p>
        <h1 className="mt-1 text-2xl font-semibold">{tx("Audit log", "سجل التدقيق")}</h1>
        <p className="text-muted-foreground mt-1 text-sm">
          {tx(
            "Search and inspect administrative events with server-side pagination.",
            "ابحث في الأحداث الإدارية واستعرضها مع تقسيم الصفحات من الخادم.",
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
              <CardTitle>{tx("Event history", "سجل الأحداث")}</CardTitle>
              <CardDescription>
                {total.toLocaleString()} {tx("matching events", "حدث مطابق")}
              </CardDescription>
            </div>
            <Button variant="outline" onClick={() => void load()} disabled={loading}>
              <RefreshCw className={`me-2 size-4 ${loading ? "animate-spin" : ""}`} />
              {tx("Refresh", "تحديث")}
            </Button>
          </div>
          <div className="flex flex-col gap-2 sm:flex-row">
            <Input
              placeholder={tx("Search action, resource, ID or actor…", "ابحث بالإجراء أو المورد أو المعرّف أو المنفذ…")}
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
          {loading && !items.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("Loading events…", "جارٍ تحميل الأحداث…")}
            </p>
          )}
          <DataTable
            columns={columns}
            data={items}
            loading={loading}
            sortByLabel={tx("Sort by", "فرز حسب")}
            sortByPlaceholder={tx("Sort by…", "فرز حسب…")}
            sortAscendingLabel={tx("Sort ascending", "ترتيب تصاعدي")}
            sortDescendingLabel={tx("Sort descending", "ترتيب تنازلي")}
            loadingMessage={tx("Loading events…", "جارٍ تحميل الأحداث…")}
            emptyMessage={tx("No audit events found.", "لم يتم العثور على أحداث تدقيق.")}
          />
          <div className="flex flex-wrap items-center justify-between gap-3 border-t pt-4">
            <p className="text-muted-foreground text-xs tabular-nums">
              {tx(`Page ${page} of ${pageCount}`, `الصفحة ${page} من ${pageCount}`)} · {PAGE_SIZE}{" "}
              {tx("per page", "في الصفحة")}
            </p>
            <div className="flex gap-2">
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPage((current) => Math.max(1, current - 1))}
                disabled={page <= 1 || loading}
              >
                <ChevronLeft className="me-1 size-4" /> {tx("Previous", "السابق")}
              </Button>
              <Button
                size="sm"
                variant="outline"
                onClick={() => setPage((current) => Math.min(pageCount, current + 1))}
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
