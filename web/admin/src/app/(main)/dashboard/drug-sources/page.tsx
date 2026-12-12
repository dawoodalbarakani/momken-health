"use client";

import { useCallback, useEffect, useState } from "react";

import { ExternalLink, RefreshCw, ShieldCheck } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { api } from "@/lib/momken/api";
import { useDemoAgent } from "@/lib/momken/use-demo-agent";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type Source = {
  id: string;
  name: string;
  base_url: string;
  country_code: string;
  trust_level: string;
  active: boolean;
  source_version: string;
  notes: string;
  verification_evidence_url: string;
  verification_notes: string;
  reviewed_at: string | null;
};
export default function DrugSourcesPage() {
  const { isArabic } = useMomkenLocale();
  const demoAgent = useDemoAgent();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [items, setItems] = useState<Source[]>([]);
  const [selected, setSelected] = useState<Source | null>(null);
  const [evidence, setEvidence] = useState("");
  const [notes, setNotes] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const load = useCallback(async () => {
    setError("");
    try {
      setItems(await api<Source[]>("/v1/admin/drugs/sources"));
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load sources");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  async function approve() {
    if (!selected) return;
    setBusy(true);
    setError("");
    try {
      await api(`/v1/admin/drugs/sources/${selected.id}/approve`, {
        method: "PATCH",
        body: JSON.stringify({ evidence_url: evidence, verification_notes: notes }),
      });
      setSelected(null);
      setEvidence("");
      setNotes("");
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Source approval failed");
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-muted-foreground text-sm">{tx("Drug catalog", "دليل الأدوية")}</p>
          <h1 className="mt-1 text-2xl font-semibold">{tx("Reference sources", "المصادر المرجعية")}</h1>
          <p className="text-muted-foreground mt-1 text-sm">
            {tx(
              "Only verified government or recognized reference sources can be activated.",
              "لا يمكن تفعيل سوى المصادر الحكومية أو المرجعية المعترف بها بعد التحقق منها.",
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
          <CardTitle>{tx("Registered sources", "المصادر المسجلة")}</CardTitle>
          <CardDescription>
            {items.length}{" "}
            {tx(
              "source records · activation requires HTTPS evidence and reviewer notes.",
              "مصدر · يتطلب التفعيل دليلاً عبر HTTPS وملاحظات المراجع.",
            )}
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {items.map((s) => (
            <div
              key={s.id}
              className="flex flex-col gap-3 rounded-lg border p-4 md:flex-row md:items-center md:justify-between"
            >
              <div className="min-w-0 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <p className="font-medium">{s.name}</p>
                  <Badge variant={s.active ? "default" : "secondary"}>
                    {s.active ? tx("Active", "نشط") : tx("Inactive", "غير نشط")}
                  </Badge>
                  <Badge variant="outline">{s.country_code || tx("Global", "عالمي")}</Badge>
                </div>
                <a
                  className="text-muted-foreground inline-flex items-center gap-1 text-sm break-all underline-offset-4 hover:underline"
                  href={s.base_url}
                  target="_blank"
                  rel="noreferrer"
                >
                  {s.base_url}
                  <ExternalLink className="size-3" />
                </a>
                <p className="text-muted-foreground text-xs">
                  {tx("Trust:", "مستوى الثقة:")} {s.trust_level.replaceAll("_", " ")} · {tx("Version:", "الإصدار:")}{" "}
                  {s.source_version || tx("Not set", "غير محدد")}
                </p>
                {s.verification_evidence_url && (
                  <a className="text-xs underline" href={s.verification_evidence_url} target="_blank" rel="noreferrer">
                    {tx("Verification evidence", "دليل التحقق")}
                  </a>
                )}
              </div>
              {!demoAgent && (
                <div className="flex shrink-0 gap-2">
                  {!s.active && (
                    <Button
                      size="sm"
                      onClick={() => {
                        setSelected(s);
                        setEvidence(s.verification_evidence_url || "");
                        setNotes(s.verification_notes || "");
                      }}
                    >
                      <ShieldCheck className="me-2 size-4" />
                      {tx("Verify & activate", "تحقق وفعّل")}
                    </Button>
                  )}
                </div>
              )}
            </div>
          ))}
          {!items.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("No registered sources returned by the API.", "لم تُرجع الواجهة أي مصادر مسجلة.")}
            </p>
          )}
        </CardContent>
      </Card>
      {!demoAgent && selected && (
        <Card className="border-primary/40">
          <CardHeader>
            <CardTitle>
              {tx("Verify source:", "التحقق من المصدر:")} {selected.name}
            </CardTitle>
            <CardDescription>
              Provide a public HTTPS evidence link and explain how the source ownership, authority and data integrity
              were checked. Minimum 30 characters.
            </CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="evidence">{tx("Evidence URL", "رابط الدليل")}</Label>
              <Input
                id="evidence"
                type="url"
                placeholder="https://…"
                value={evidence}
                onChange={(e) => setEvidence(e.target.value)}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="notes">{tx("Verification notes", "ملاحظات التحقق")}</Label>
              <Textarea
                id="notes"
                rows={4}
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
                placeholder={tx(
                  "Describe verification steps and evidence reviewed…",
                  "صف خطوات التحقق والأدلة التي تمت مراجعتها…",
                )}
              />
            </div>
            <div className="flex gap-2">
              <Button onClick={approve} disabled={busy || !evidence.startsWith("https://") || notes.trim().length < 30}>
                {busy ? tx("Saving…", "جارٍ الحفظ…") : tx("Approve and activate", "اعتماد وتفعيل")}
              </Button>
              <Button variant="outline" onClick={() => setSelected(null)}>
                {tx("Cancel", "إلغاء")}
              </Button>
            </div>
          </CardContent>
        </Card>
      )}
    </div>
  );
}
