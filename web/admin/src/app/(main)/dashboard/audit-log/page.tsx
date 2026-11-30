"use client";
import { useCallback, useEffect, useState } from "react";

import { RefreshCw } from "lucide-react";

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
export default function AuditLogPage() {
  const { isArabic } = useMomkenLocale();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [items, setItems] = useState<Event[]>([]);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const load = useCallback(async () => {
    try {
      setItems(await api<Event[]>("/v1/admin/audit"));
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load audit log");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  const filtered = items.filter((x) =>
    `${x.action} ${x.resource_type} ${x.resource_id} ${x.actor_id}`.toLowerCase().includes(query.toLowerCase()),
  );
  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-muted-foreground text-sm">{tx("Platform", "المنصة")}</p>
        <h1 className="mt-1 text-2xl font-semibold">{tx("Audit log", "سجل التدقيق")}</h1>
        <p className="text-muted-foreground mt-1 text-sm">
          {tx(
            "Administrative and platform events recorded by the backend.",
            "الأحداث الإدارية وأحداث المنصة المسجلة في الخادم.",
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
              <CardDescription>{tx("Latest 500 events", "أحدث ٥٠٠ حدث")}</CardDescription>
            </div>
            <Button variant="outline" onClick={load}>
              <RefreshCw className="me-2 size-4" />
              {tx("Refresh", "تحديث")}
            </Button>
          </div>
          <Input
            placeholder={tx("Filter events…", "تصفية الأحداث…")}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </CardHeader>
        <CardContent className="space-y-2">
          {filtered.map((x) => (
            <div
              key={x.id}
              className="flex flex-col gap-2 rounded-lg border p-3 sm:flex-row sm:items-center sm:justify-between"
            >
              <div>
                <p className="font-medium">{x.action.replaceAll("_", " ")}</p>
                <div className="mt-1 flex flex-wrap gap-1">
                  <Badge variant="outline">{x.resource_type}</Badge>
                  {x.resource_id && <Badge variant="secondary">{x.resource_id}</Badge>}
                </div>
                <p className="text-muted-foreground mt-1 text-xs">
                  {tx("Actor:", "المنفذ:")} {x.actor_id || tx("System", "النظام")}
                </p>
              </div>
              <time className="text-muted-foreground text-xs">{new Date(x.occurred_at).toLocaleString()}</time>
            </div>
          ))}
          {!filtered.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("No audit events found.", "لم يتم العثور على أحداث تدقيق.")}
            </p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
