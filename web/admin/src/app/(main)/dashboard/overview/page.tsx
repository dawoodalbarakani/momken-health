"use client";

import { useCallback, useEffect, useState } from "react";

import Link from "next/link";

import { Activity, ArrowUpRight, ClipboardList, Database, FileText, Pill, ShieldCheck, Users } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { api } from "@/lib/momken/api";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type Overview = {
  metrics: {
    active_users: number;
    patient_profiles: number;
    medical_records: number;
    medicines: number;
    active_sources: number;
    pending_imports: number;
    audit_events_24h: number;
  };
  recent_activity: { id: string; action: string; resource_type: string; resource_id: string; occurred_at: string }[];
};
const cards = [
  { key: "active_users", label: "Active accounts", icon: Users },
  { key: "patient_profiles", label: "Patient profiles", icon: Activity },
  { key: "medical_records", label: "Medical records", icon: FileText },
  { key: "medicines", label: "Catalog medicines", icon: Pill },
  { key: "active_sources", label: "Verified active sources", icon: ShieldCheck },
  {
    key: "pending_imports",
    label: "Imports awaiting review",
    icon: ClipboardList,
  },
  { key: "audit_events_24h", label: "Audit events · 24h", icon: Database },
] as const;
export default function OverviewPage() {
  const { isArabic } = useMomkenLocale();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [data, setData] = useState<Overview | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const load = useCallback(async () => {
    setLoading(true);
    setError("");
    try {
      setData(await api<Overview>("/v1/admin/overview"));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load platform metrics");
    } finally {
      setLoading(false);
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  return (
    <div className="@container/main flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-muted-foreground text-sm">{tx("Platform administration", "إدارة المنصة")}</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight">{tx("Overview", "نظرة عامة")}</h1>
          <p className="text-muted-foreground mt-1 text-sm">
            {tx(
              "Live counts from the Momken Health database. No sample metrics.",
              "إحصاءات مباشرة من قاعدة بيانات ممكن هيلث، دون بيانات تجريبية.",
            )}
          </p>
        </div>
        <Button variant="outline" onClick={load} disabled={loading}>
          <Activity className="me-2 size-4" />
          {tx("Refresh data", "تحديث البيانات")}
        </Button>
      </div>
      {error && (
        <div
          role="alert"
          className="border-destructive/30 bg-destructive/5 text-destructive rounded-lg border p-4 text-sm"
        >
          {error}
        </div>
      )}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {cards.map(({ key, label, icon: Icon }) => (
          <Card key={key}>
            <CardContent className="flex items-center justify-between p-5">
              <div>
                <p className="text-muted-foreground text-sm">
                  {isArabic
                    ? ({
                        "Active accounts": "الحسابات النشطة",
                        "Patient profiles": "ملفات المرضى",
                        "Medical records": "السجلات الطبية",
                        "Catalog medicines": "الأدوية في الدليل",
                        "Verified active sources": "المصادر النشطة الموثقة",
                        "Imports awaiting review": "عمليات استيراد بانتظار المراجعة",
                        "Audit events · 24h": "أحداث التدقيق · ٢٤ ساعة",
                      }[label] ?? label)
                    : label}
                </p>
                <p className="mt-2 text-3xl font-semibold tabular-nums">
                  {loading ? "—" : (data?.metrics[key] ?? 0).toLocaleString()}
                </p>
              </div>
              <div className="bg-muted rounded-xl p-3">
                <Icon className="text-muted-foreground size-5" />
              </div>
            </CardContent>
          </Card>
        ))}
      </div>
      <div className="grid gap-4 xl:grid-cols-[1.4fr_1fr]">
        <Card>
          <CardHeader>
            <CardTitle>{tx("Recent platform activity", "أحدث أنشطة المنصة")}</CardTitle>
            <CardDescription>
              {tx("Latest events recorded in the audit ledger.", "أحدث الأحداث المسجلة في سجل التدقيق.")}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-3">
            {loading && <p className="text-muted-foreground text-sm">{tx("Loading activity…", "جارٍ تحميل النشاط…")}</p>}
            {!loading &&
              data?.recent_activity.map((event) => (
                <div
                  key={event.id}
                  className="flex flex-wrap items-center justify-between gap-2 border-b pb-3 last:border-0"
                >
                  <div>
                    <p className="text-sm font-medium">{event.action.replaceAll("_", " ")}</p>
                    <p className="text-muted-foreground text-xs">
                      {event.resource_type}
                      {event.resource_id ? ` · ${event.resource_id}` : ""}
                    </p>
                  </div>
                  <time className="text-muted-foreground text-xs">{new Date(event.occurred_at).toLocaleString()}</time>
                </div>
              ))}
            {!loading && !data?.recent_activity.length && (
              <p className="text-muted-foreground rounded-lg border border-dashed p-6 text-center text-sm">
                {tx("No audit events have been recorded yet.", "لم يتم تسجيل أي أحداث تدقيق بعد.")}
              </p>
            )}
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>{tx("Administration shortcuts", "اختصارات الإدارة")}</CardTitle>
            <CardDescription>
              {tx("Common catalog and account operations.", "عمليات شائعة لإدارة الدليل والحسابات.")}
            </CardDescription>
          </CardHeader>
          <CardContent className="grid gap-2">
            {[
              {
                href: "/dashboard/drug-imports",
                title: tx("Review medicine imports", "مراجعة استيراد الأدوية"),
                desc: tx("Approve or reject staged catalog batches", "اعتماد دفعات الدليل أو رفضها"),
              },
              {
                href: "/dashboard/drug-sources",
                title: tx("Manage reference sources", "إدارة المصادر المرجعية"),
                desc: tx("Verify evidence before activating sources", "التحقق من الأدلة قبل تفعيل المصادر"),
              },
              {
                href: "/dashboard/users",
                title: tx("Manage accounts", "إدارة الحسابات"),
                desc: tx("Review roles and account status", "مراجعة الأدوار وحالة الحسابات"),
              },
              {
                href: "/dashboard/audit-log",
                title: tx("Inspect audit log", "استعراض سجل التدقيق"),
                desc: tx("Review recorded administrative actions", "مراجعة الإجراءات الإدارية المسجلة"),
              },
            ].map((x) => (
              <Button key={x.href} asChild variant="outline" className="h-auto justify-between py-3">
                <Link href={x.href}>
                  <span className="text-start">
                    <span className="block text-sm font-medium">{x.title}</span>
                    <span className="text-muted-foreground block text-xs font-normal">{x.desc}</span>
                  </span>
                  <ArrowUpRight className="size-4 shrink-0" />
                </Link>
              </Button>
            ))}
          </CardContent>
        </Card>
      </div>
      <div className="text-muted-foreground flex items-center gap-2 text-xs">
        <Badge variant="outline">{tx("Live database", "قاعدة بيانات مباشرة")}</Badge>
        <span>
          {tx(
            "Metrics are returned by the authenticated platform-admin API.",
            "يتم جلب الإحصاءات من واجهة إدارة المنصة الموثقة.",
          )}
        </span>
      </div>
    </div>
  );
}
