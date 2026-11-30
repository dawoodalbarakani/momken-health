"use client";
import { useCallback, useEffect, useState } from "react";

import { RefreshCw } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { api } from "@/lib/momken/api";
import { useMomkenLocale } from "@/lib/momken/use-locale";

type Patient = {
  id: string;
  full_name: string;
  phone: string;
  date_of_birth: { String: string; Valid: boolean };
  sex: { String: string; Valid: boolean };
  blood_type: { String: string; Valid: boolean };
  updated_at: string;
};
export default function PatientsPage() {
  const { isArabic } = useMomkenLocale();
  const tx = (en: string, ar: string) => (isArabic ? ar : en);
  const [items, setItems] = useState<Patient[]>([]);
  const [query, setQuery] = useState("");
  const [error, setError] = useState("");
  const load = useCallback(async () => {
    try {
      setItems(await api<Patient[]>("/v1/admin/patients"));
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load patient profiles");
    }
  }, []);
  useEffect(() => {
    void load();
  }, [load]);
  const filtered = items.filter((p) => `${p.full_name} ${p.phone}`.toLowerCase().includes(query.toLowerCase()));
  return (
    <div className="flex flex-col gap-6">
      <div>
        <p className="text-muted-foreground text-sm">{tx("Platform", "المنصة")}</p>
        <h1 className="mt-1 text-2xl font-semibold">{tx("Patient profiles", "ملفات المرضى")}</h1>
        <p className="text-muted-foreground mt-1 text-sm">
          Restricted patient directory. Clinical records remain scoped to patient workflows and are not exposed in this
          overview.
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
              <CardTitle>{tx("Registered patients", "المرضى المسجلون")}</CardTitle>
              <CardDescription>
                {items.length} {tx("profiles", "ملفاً")}
              </CardDescription>
            </div>
            <Button variant="outline" onClick={load}>
              <RefreshCw className="me-2 size-4" />
              {tx("Refresh", "تحديث")}
            </Button>
          </div>
          <Input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={tx("Search name or phone…", "ابحث بالاسم أو رقم الهاتف…")}
          />
        </CardHeader>
        <CardContent className="space-y-2">
          {filtered.map((p) => (
            <div key={p.id} className="flex flex-wrap items-center justify-between gap-3 rounded-lg border p-3">
              <div>
                <p className="font-medium">{p.full_name || tx("Unnamed patient", "مريض بدون اسم")}</p>
                <p className="text-muted-foreground text-sm">{p.phone}</p>
                <p className="text-muted-foreground mt-1 text-xs">
                  {tx("Updated", "آخر تحديث")} {new Date(p.updated_at).toLocaleDateString()}
                </p>
              </div>
              <div className="flex flex-wrap gap-1">
                <Badge variant="outline">
                  {p.sex?.Valid ? p.sex.String : tx("Sex not provided", "الجنس غير محدد")}
                </Badge>
                <Badge variant="outline">
                  {p.blood_type?.Valid ? p.blood_type.String : tx("Blood type not provided", "فصيلة الدم غير محددة")}
                </Badge>
                <Badge variant="outline">
                  {p.date_of_birth?.Valid ? p.date_of_birth.String : tx("DOB not provided", "تاريخ الميلاد غير محدد")}
                </Badge>
              </div>
            </div>
          ))}
          {!filtered.length && (
            <p className="text-muted-foreground py-8 text-center text-sm">
              {tx("No patient profiles found.", "لم يتم العثور على ملفات مرضى.")}
            </p>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
