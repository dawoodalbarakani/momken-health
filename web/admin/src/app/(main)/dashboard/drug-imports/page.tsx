"use client";

import { useCallback, useEffect, useState } from "react";

import { Check, Eye, RefreshCw, X } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Textarea } from "@/components/ui/textarea";
import { api } from "@/lib/momken/api";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type Batch = {
  id: string;
  source: string;
  country_code: string;
  source_version: string;
  checksum_sha256: string;
  status: string;
  created_at: string;
  reviewed_at: string | null;
  imported_at: string | null;
  rejection_reason: string;
  product_count: number;
};
function batchStatusVariant(status: string): "default" | "secondary" | "outline" {
  if (status === "pending_review") return "secondary";
  if (status === "imported") return "default";
  return "outline";
}
type Detail = {
  id: string;
  source: string;
  country_code: string;
  source_version: string;
  checksum_sha256: string;
  status: string;
  rejection_reason: string;
  products: {
    brand_name: string;
    generic_name: string;
    form: string;
    route: string;
    strength: string;
    ingredients: { name: string; amount: string }[];
    packages: { barcode: string; pack_size: string }[];
  }[];
};
export default function DrugImportsPage() {
  const { isArabic } = useMomkenLocale();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [items, setItems] = useState<Batch[]>([]);
  const [detail, setDetail] = useState<Detail | null>(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const load = useCallback(async () => {
    setError("");
    try {
      setItems(await api<Batch[]>("/v1/admin/drugs/imports"));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load import batches");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  async function inspect(id: string) {
    setError("");
    try {
      setDetail(await api<Detail>(`/v1/admin/drugs/imports/${id}`));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load batch detail");
    }
  }
  async function decide(action: "approve" | "reject") {
    if (!detail) return;
    if (action === "reject" && !reason.trim()) return;
    setBusy(true);
    setError("");
    try {
      await api(`/v1/admin/drugs/imports/${detail.id}/${action}`, {
        method: "PATCH",
        ...(action === "reject" ? { body: JSON.stringify({ reason }) } : {}),
      });
      setDetail(null);
      setReason("");
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Review action failed");
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-muted-foreground text-sm">{tx("Drug catalog", "دليل الأدوية")}</p>
          <h1 className="mt-1 text-2xl font-semibold">{tx("Import reviews", "مراجعة الاستيراد")}</h1>
          <p className="text-muted-foreground mt-1 text-sm">
            {tx(
              "Staged batches are not searchable until approved and imported.",
              "لا تظهر الدفعات المرحلية في البحث حتى اعتمادها واستيرادها.",
            )}
          </p>
        </div>
        <Button variant="outline" onClick={load}>
          <RefreshCw className="me-2 size-4" />
          {tx("Refresh", "تحديث")}
        </Button>
      </div>
      {error && (
        <p
          role="alert"
          className="border-destructive/30 bg-destructive/5 text-destructive rounded-md border p-3 text-sm"
        >
          {error}
        </p>
      )}
      <Card>
        <CardHeader>
          <CardTitle>{tx("Import batches", "دفعات الاستيراد")}</CardTitle>
          <CardDescription>
            {tx("Most recent 200 batches from the backend.", "أحدث ٢٠٠ دفعة من الخادم.")}
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {items.map((b) => (
            <div
              key={b.id}
              className="flex flex-col gap-3 rounded-lg border p-4 md:flex-row md:items-center md:justify-between"
            >
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="font-medium">{b.source}</span>
                  <Badge variant={batchStatusVariant(b.status)}>{b.status.replaceAll("_", " ")}</Badge>
                  <Badge variant="outline">{b.country_code}</Badge>
                </div>
                <p className="text-muted-foreground text-xs">
                  {b.product_count} {tx("products", "منتجاً")} · {b.source_version} ·{" "}
                  {new Date(b.created_at).toLocaleString()}
                </p>
                <p className="text-muted-foreground font-mono text-[11px] break-all">SHA-256: {b.checksum_sha256}</p>
                {b.rejection_reason && (
                  <p className="text-destructive text-xs">
                    {tx("Reason:", "السبب:")} {b.rejection_reason}
                  </p>
                )}
              </div>
              <Button size="sm" variant="outline" onClick={() => inspect(b.id)}>
                <Eye className="me-2 size-4" />
                {tx("Inspect", "استعراض")}
              </Button>
            </div>
          ))}
          {!items.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("No import batches are available.", "لا توجد دفعات استيراد متاحة.")}
            </p>
          )}
        </CardContent>
      </Card>
      {detail && (
        <Card className="border-primary/40">
          <CardHeader>
            <CardTitle>{tx("Review batch", "مراجعة الدفعة")}</CardTitle>
            <CardDescription>
              {detail.source} · {detail.country_code} · {detail.source_version}
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="bg-muted rounded-md p-3 font-mono text-xs break-all">
              Batch {detail.id}
              <br />
              SHA-256 {detail.checksum_sha256}
            </div>
            <div className="max-h-96 space-y-3 overflow-auto">
              {detail.products.map((p, _i) => (
                <div key={`${p.brand_name}-${p.generic_name}-${p.strength}`} className="rounded-lg border p-3">
                  <p className="font-medium">
                    {p.brand_name} <span className="text-muted-foreground font-normal">/ {p.generic_name}</span>
                  </p>
                  <p className="text-muted-foreground text-xs">
                    {p.strength} · {p.form} · {p.route}
                  </p>
                  <p className="mt-2 text-xs">
                    {tx("Ingredients:", "المكونات:")}{" "}
                    {p.ingredients.map((x) => `${x.name} (${x.amount})`).join(", ") || tx("Not supplied", "غير متوفرة")}
                  </p>
                  <p className="text-muted-foreground mt-1 text-xs">
                    {tx("Packages:", "العبوات:")}{" "}
                    {p.packages.map((x) => `${x.barcode} (${x.pack_size})`).join(", ") || tx("None", "لا توجد")}
                  </p>
                </div>
              ))}
            </div>
            {detail.status === "pending_review" && (
              <>
                <Textarea
                  rows={2}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder={tx("Rejection reason (required only when rejecting)", "سبب الرفض (مطلوب عند الرفض فقط)")}
                />
                <div className="flex flex-wrap gap-2">
                  <Button disabled={busy} onClick={() => decide("approve")}>
                    <Check className="me-2 size-4" />
                    {tx("Approve and import", "اعتماد واستيراد")}
                  </Button>
                  <Button disabled={busy || !reason.trim()} variant="destructive" onClick={() => decide("reject")}>
                    <X className="me-2 size-4" />
                    {tx("Reject batch", "رفض الدفعة")}
                  </Button>
                  <Button variant="outline" onClick={() => setDetail(null)}>
                    {tx("Close", "إغلاق")}
                  </Button>
                </div>
              </>
            )}
            {detail.status !== "pending_review" && (
              <Button variant="outline" onClick={() => setDetail(null)}>
                {tx("Close review", "إغلاق المراجعة")}
              </Button>
            )}
          </CardContent>
        </Card>
      )}
    </div>
  );
}
