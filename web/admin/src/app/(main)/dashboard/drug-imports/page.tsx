"use client";

import { useCallback, useEffect, useMemo, useState } from "react";

import { Check, Eye, FileUp, RefreshCw, X } from "lucide-react";

import { DataTable, type DataTableColumnDef } from "@/components/data-table";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { api } from "@/lib/momken/api";
import { useDemoAgent } from "@/lib/momken/use-demo-agent";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type DrugSource = { id: string; name: string; country_code: string; active: boolean };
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
  const demoAgent = useDemoAgent();
  const tx = useCallback((en: string, ar: string) => (isArabic ? ar : en), [isArabic]);
  const [items, setItems] = useState<Batch[]>([]);
  const [sources, setSources] = useState<DrugSource[]>([]);
  const [sourceId, setSourceId] = useState("");
  const [sourceVersion, setSourceVersion] = useState("");
  const [payloadText, setPayloadText] = useState('{"products":[]}');
  const [staging, setStaging] = useState(false);
  const [stageMessage, setStageMessage] = useState("");
  const [detail, setDetail] = useState<Detail | null>(null);
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const load = useCallback(async () => {
    setError("");
    try {
      const [batches, registeredSources] = await Promise.all([
        api<Batch[]>("/v1/admin/drugs/imports"),
        api<DrugSource[]>("/v1/admin/drugs/sources"),
      ]);
      setItems(batches);
      setSources(registeredSources);
      setSourceId((current) => current || registeredSources.find((source) => source.active)?.id || "");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load import batches");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  const inspect = useCallback(async (id: string) => {
    setError("");
    try {
      setDetail(await api<Detail>(`/v1/admin/drugs/imports/${id}`));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load batch detail");
    }
  }, []);
  const columns = useMemo<DataTableColumnDef<Batch>[]>(
    () => [
      {
        accessorKey: "source",
        header: tx("Source", "المصدر"),
        cell: ({ row }) => <span className="font-medium">{row.original.source}</span>,
      },
      {
        accessorKey: "status",
        header: tx("Status", "الحالة"),
        cell: ({ row }) => (
          <Badge variant={batchStatusVariant(row.original.status)}>{row.original.status.replaceAll("_", " ")}</Badge>
        ),
      },
      { accessorKey: "country_code", header: tx("Country", "الدولة") },
      {
        accessorKey: "product_count",
        header: tx("Products", "المنتجات"),
        cell: ({ row }) => <span className="tabular-nums">{row.original.product_count}</span>,
      },
      { accessorKey: "source_version", header: tx("Dataset version", "إصدار البيانات") },
      {
        accessorKey: "created_at",
        header: tx("Submitted", "تاريخ الإرسال"),
        cell: ({ row }) => (
          <time className="text-muted-foreground text-xs">{new Date(row.original.created_at).toLocaleString()}</time>
        ),
      },
      {
        accessorKey: "checksum_sha256",
        header: "SHA-256",
        cell: ({ row }) => (
          <span className="font-mono text-xs" title={row.original.checksum_sha256}>
            {row.original.checksum_sha256.slice(0, 12)}…
          </span>
        ),
      },
      {
        id: "actions",
        header: tx("Actions", "الإجراءات"),
        enableSorting: false,
        cell: ({ row }) => (
          <Button size="sm" variant="outline" onClick={() => void inspect(row.original.id)}>
            <Eye className="me-2 size-4" />
            {tx("Inspect", "استعراض")}
          </Button>
        ),
      },
    ],
    [inspect, tx],
  );
  async function stageImport() {
    setError("");
    setStageMessage("");
    const source = sources.find((item) => item.id === sourceId);
    if (!source?.active) {
      setError(tx("Choose an active, verified reference source first.", "اختر مصدراً مرجعياً نشطاً وموثقاً أولاً."));
      return;
    }
    if (!sourceVersion.trim()) {
      setError(tx("Enter the source dataset version.", "أدخل إصدار مجموعة بيانات المصدر."));
      return;
    }
    let payload: unknown;
    try {
      payload = JSON.parse(payloadText);
    } catch {
      setError(tx("The import payload is not valid JSON.", "بيانات الاستيراد ليست بصيغة JSON صحيحة."));
      return;
    }
    if (
      !payload ||
      typeof payload !== "object" ||
      !Array.isArray((payload as { products?: unknown }).products) ||
      !(payload as { products: unknown[] }).products.length
    ) {
      setError(
        tx("Payload must contain a non-empty products array.", "يجب أن تحتوي البيانات على مصفوفة منتجات غير فارغة."),
      );
      return;
    }
    setStaging(true);
    try {
      const result = await api<{ id: string; status: string; message: string }>("/v1/admin/drugs/imports", {
        method: "POST",
        body: JSON.stringify({
          source_id: source.id,
          country_code: source.country_code,
          source_version: sourceVersion.trim(),
          payload,
        }),
      });
      setStageMessage(
        tx(
          `Batch ${result.id} was staged for review. It is not searchable yet.`,
          `تم تسجيل الدفعة ${result.id} للمراجعة. لن تظهر في البحث قبل اعتمادها.`,
        ),
      );
      setPayloadText('{"products":[]}');
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : tx("Unable to stage import.", "تعذر تسجيل دفعة الاستيراد."));
    } finally {
      setStaging(false);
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
      {!demoAgent && (
        <>
          <Card>
            <CardHeader>
              <CardTitle>{tx("Stage a verified dataset", "تجهيز مجموعة بيانات موثقة")}</CardTitle>
              <CardDescription>
                {tx(
                  "Submit a JSON dataset from an approved source. Submission only stages it; a reviewer must inspect and approve it before medicines become searchable.",
                  "أرسل بيانات JSON من مصدر موثق. الإرسال يجهزها للمراجعة فقط، ويجب على المراجع فحصها واعتمادها قبل ظهور الأدوية في البحث.",
                )}
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid gap-3 md:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="drug-source">{tx("Verified source", "المصدر الموثق")}</Label>
                  <select
                    id="drug-source"
                    value={sourceId}
                    onChange={(event) => setSourceId(event.target.value)}
                    className="border-input bg-background h-9 w-full rounded-md border px-3 text-sm"
                    disabled={!sources.some((source) => source.active)}
                  >
                    <option value="">{tx("Select an active source", "اختر مصدراً نشطاً")}</option>
                    {sources
                      .filter((source) => source.active)
                      .map((source) => (
                        <option key={source.id} value={source.id}>
                          {source.name} · {source.country_code}
                        </option>
                      ))}
                  </select>
                  {!sources.some((source) => source.active) && (
                    <p className="text-muted-foreground text-xs">
                      {tx(
                        "No verified active source is available. Verify a source in Reference Sources first.",
                        "لا يوجد مصدر نشط موثق. وثّق مصدراً أولاً من صفحة المصادر المرجعية.",
                      )}
                    </p>
                  )}
                </div>
                <div className="space-y-2">
                  <Label htmlFor="source-version">{tx("Dataset version", "إصدار مجموعة البيانات")}</Label>
                  <Input
                    id="source-version"
                    value={sourceVersion}
                    onChange={(event) => setSourceVersion(event.target.value)}
                    placeholder="2026-12"
                    maxLength={100}
                  />
                </div>
              </div>
              <div className="space-y-2">
                <Label htmlFor="drug-import-json">{tx("Import payload (JSON)", "بيانات الاستيراد (JSON)")}</Label>
                <Textarea
                  id="drug-import-json"
                  rows={10}
                  value={payloadText}
                  onChange={(event) => setPayloadText(event.target.value)}
                  className="font-mono text-xs"
                  spellCheck={false}
                />
                <p className="text-muted-foreground text-xs">
                  {tx(
                    "Required shape: { products: [...] }. Each product needs a source_reference HTTPS URL, identity, strength and active ingredients. Package barcodes must be valid GTINs.",
                    "البنية المطلوبة: { products: [...] }. يجب أن يحتوي كل منتج على رابط مصدر HTTPS والهوية والتركيز والمكونات الفعالة. يجب أن تكون باركودات العبوات GTIN صحيحة.",
                  )}
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-3">
                <Button
                  onClick={stageImport}
                  disabled={
                    staging ||
                    !sourceId ||
                    !sourceVersion.trim() ||
                    !sources.some((source) => source.id === sourceId && source.active)
                  }
                >
                  <FileUp className="me-2 size-4" />
                  {staging ? tx("Staging…", "جارٍ التجهيز…") : tx("Submit for review", "إرسال للمراجعة")}
                </Button>
                {stageMessage && (
                  <p role="status" className="text-sm text-green-700 dark:text-green-400">
                    {stageMessage}
                  </p>
                )}
              </div>
            </CardContent>
          </Card>
          <Card>
            <CardHeader>
              <CardTitle>{tx("Stage a verified dataset", "تجهيز مجموعة بيانات موثقة")}</CardTitle>
              <CardDescription>
                {tx(
                  "Submit a JSON dataset from an approved source. Submission only stages it; a reviewer must inspect and approve it before medicines become searchable.",
                  "أرسل بيانات JSON من مصدر موثق. الإرسال يجهزها للمراجعة فقط، ويجب على المراجع فحصها واعتمادها قبل ظهور الأدوية في البحث.",
                )}
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="grid gap-3 md:grid-cols-2">
                <div className="space-y-2">
                  <Label htmlFor="drug-source">{tx("Verified source", "المصدر الموثق")}</Label>
                  <select
                    id="drug-source"
                    value={sourceId}
                    onChange={(event) => setSourceId(event.target.value)}
                    className="border-input bg-background h-9 w-full rounded-md border px-3 text-sm"
                    disabled={!sources.some((source) => source.active)}
                  >
                    <option value="">{tx("Select an active source", "اختر مصدراً نشطاً")}</option>
                    {sources
                      .filter((source) => source.active)
                      .map((source) => (
                        <option key={source.id} value={source.id}>
                          {source.name} · {source.country_code}
                        </option>
                      ))}
                  </select>
                  {!sources.some((source) => source.active) && (
                    <p className="text-muted-foreground text-xs">
                      {tx(
                        "No verified active source is available. Verify a source in Reference Sources first.",
                        "لا يوجد مصدر نشط موثق. وثّق مصدراً أولاً من صفحة المصادر المرجعية.",
                      )}
                    </p>
                  )}
                </div>
                <div className="space-y-2">
                  <Label htmlFor="source-version">{tx("Dataset version", "إصدار مجموعة البيانات")}</Label>
                  <Input
                    id="source-version"
                    value={sourceVersion}
                    onChange={(event) => setSourceVersion(event.target.value)}
                    placeholder="2026-12"
                    maxLength={100}
                  />
                </div>
              </div>
              <div className="space-y-2">
                <Label htmlFor="drug-import-json">{tx("Import payload (JSON)", "بيانات الاستيراد (JSON)")}</Label>
                <Textarea
                  id="drug-import-json"
                  rows={10}
                  value={payloadText}
                  onChange={(event) => setPayloadText(event.target.value)}
                  className="font-mono text-xs"
                  spellCheck={false}
                />
                <p className="text-muted-foreground text-xs">
                  {tx(
                    "Required shape: { products: [...] }. Each product needs a source_reference HTTPS URL, identity, strength and active ingredients. Package barcodes must be valid GTINs.",
                    "البنية المطلوبة: { products: [...] }. يجب أن يحتوي كل منتج على رابط مصدر HTTPS والهوية والتركيز والمكونات الفعالة. يجب أن تكون باركودات العبوات GTIN صحيحة.",
                  )}
                </p>
              </div>
              <div className="flex flex-wrap items-center gap-3">
                <Button
                  onClick={stageImport}
                  disabled={
                    staging ||
                    !sourceId ||
                    !sourceVersion.trim() ||
                    !sources.some((source) => source.id === sourceId && source.active)
                  }
                >
                  <FileUp className="me-2 size-4" />
                  {staging ? tx("Staging…", "جارٍ التجهيز…") : tx("Submit for review", "إرسال للمراجعة")}
                </Button>
                {stageMessage && (
                  <p role="status" className="text-sm text-green-700 dark:text-green-400">
                    {stageMessage}
                  </p>
                )}
              </div>
            </CardContent>
          </Card>
        </>
      )}
      <Card>
        <CardHeader>
          <CardTitle>{tx("Import batches", "دفعات الاستيراد")}</CardTitle>
          <CardDescription>
            {tx("Most recent 200 batches from the backend.", "أحدث ٢٠٠ دفعة من الخادم.")}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <DataTable
            columns={columns}
            data={items}
            sortByLabel={tx("Sort by", "فرز حسب")}
            sortByPlaceholder={tx("Sort by…", "فرز حسب…")}
            sortAscendingLabel={tx("Sort ascending", "ترتيب تصاعدي")}
            sortDescendingLabel={tx("Sort descending", "ترتيب تنازلي")}
            emptyMessage={tx("No import batches are available.", "لا توجد دفعات استيراد متاحة.")}
            loadingMessage=""
          />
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
