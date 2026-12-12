"use client";
import { type FormEvent, useCallback, useEffect, useMemo, useState } from "react";

import { ChevronLeft, ChevronRight, Pencil, RefreshCw, Search } from "lucide-react";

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

type Patient = {
  id: string;
  full_name: string;
  phone: string;
  date_of_birth: { String: string; Valid: boolean };
  sex: { String: string; Valid: boolean };
  blood_type: { String: string; Valid: boolean };
  updated_at: string;
};
const PAGE_SIZE = 50;
export default function PatientsPage() {
  const { isArabic } = useMomkenLocale();
  const demoAgent = useDemoAgent();
  const tx = useCallback((en: string, ar: string) => (isArabic ? ar : en), [isArabic]);
  const [items, setItems] = useState<Patient[]>([]);
  const [searchTerm, setSearchTerm] = useState("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState<Patient | null>(null);
  const [editName, setEditName] = useState("");
  const [editDob, setEditDob] = useState("");
  const [editSex, setEditSex] = useState("");
  const [editBlood, setEditBlood] = useState("");
  const [saving, setSaving] = useState(false);
  const load = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({ page: String(page), page_size: String(PAGE_SIZE) });
      if (query.trim()) params.set("q", query.trim());
      const response = await api<unknown>(`/v1/admin/patients?${params.toString()}`);
      const result = normalizeListResponse<Patient>(response, PAGE_SIZE);
      setItems(result.items);
      setTotal(result.total);
      setError("");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to load patient profiles");
    } finally {
      setLoading(false);
    }
  }, [page, query]);
  useEffect(() => {
    void load();
  }, [load]);
  const openEdit = useCallback((patient: Patient) => {
    setEditing(patient);
    setEditName(patient.full_name);
    setEditDob(patient.date_of_birth.Valid ? patient.date_of_birth.String : "");
    setEditSex(patient.sex.Valid ? patient.sex.String : "");
    setEditBlood(patient.blood_type.Valid ? patient.blood_type.String : "");
  }, []);
  async function savePatient(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!editing) return;
    setSaving(true);
    setError("");
    try {
      await api(`/v1/admin/patients/${editing.id}`, {
        method: "PATCH",
        body: JSON.stringify({
          full_name: editName.trim(),
          date_of_birth: editDob,
          sex: editSex,
          blood_type: editBlood.trim(),
        }),
      });
      setEditing(null);
      await load();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Unable to update patient profile");
    } finally {
      setSaving(false);
    }
  }
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const columns = useMemo<DataTableColumnDef<Patient>[]>(
    () => [
      {
        accessorKey: "full_name",
        header: tx("Patient", "المريض"),
        cell: ({ row }) => (
          <span className="font-medium">{row.original.full_name || tx("Unnamed patient", "مريض بدون اسم")}</span>
        ),
      },
      { accessorKey: "phone", header: tx("Phone", "الهاتف") },
      {
        accessorFn: (patient) => (patient.sex.Valid ? patient.sex.String : ""),
        id: "sex",
        header: tx("Sex", "الجنس"),
        cell: ({ row }) => (
          <Badge variant="outline">
            {row.original.sex.Valid ? row.original.sex.String : tx("Not provided", "غير محدد")}
          </Badge>
        ),
      },
      {
        accessorFn: (patient) => (patient.blood_type.Valid ? patient.blood_type.String : ""),
        id: "blood_type",
        header: tx("Blood type", "فصيلة الدم"),
        cell: ({ row }) => (
          <Badge variant="outline">
            {row.original.blood_type.Valid ? row.original.blood_type.String : tx("Not provided", "غير محددة")}
          </Badge>
        ),
      },
      {
        accessorFn: (patient) => (patient.date_of_birth.Valid ? patient.date_of_birth.String : ""),
        id: "date_of_birth",
        header: tx("Date of birth", "تاريخ الميلاد"),
        cell: ({ row }) =>
          row.original.date_of_birth.Valid ? row.original.date_of_birth.String : tx("Not provided", "غير محدد"),
      },
      {
        accessorKey: "updated_at",
        header: tx("Last updated", "آخر تحديث"),
        cell: ({ row }) => new Date(row.original.updated_at).toLocaleDateString(),
      },
      {
        id: "actions",
        header: tx("Actions", "الإجراءات"),
        enableSorting: false,
        cell: ({ row }) =>
          demoAgent ? (
            <span className="text-muted-foreground">—</span>
          ) : (
            <Button size="sm" variant="outline" onClick={() => openEdit(row.original)}>
              <Pencil className="me-1 size-4" />
              {tx("Edit", "تعديل")}
            </Button>
          ),
      },
    ],
    [demoAgent, openEdit, tx],
  );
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
      {!demoAgent && (
        <Dialog
          open={editing !== null}
          onOpenChange={(open) => {
            if (!open) setEditing(null);
          }}
        >
          <DialogContent className="sm:max-w-lg">
            <DialogHeader>
              <DialogTitle>{tx("Edit patient profile", "تعديل ملف المريض")}</DialogTitle>
              <DialogDescription>{editing?.phone}</DialogDescription>
            </DialogHeader>
            <form className="space-y-4" onSubmit={savePatient}>
              <div className="space-y-1 text-sm">
                <label htmlFor="patient-edit-name">{tx("Full name", "الاسم الكامل")}</label>
                <Input
                  id="patient-edit-name"
                  required
                  maxLength={200}
                  value={editName}
                  onChange={(event) => setEditName(event.target.value)}
                />
              </div>
              <div className="space-y-1 text-sm">
                <label htmlFor="patient-edit-dob">{tx("Date of birth", "تاريخ الميلاد")}</label>
                <Input
                  id="patient-edit-dob"
                  type="date"
                  value={editDob}
                  onChange={(event) => setEditDob(event.target.value)}
                />
              </div>
              <div className="space-y-1 text-sm">
                <label htmlFor="patient-edit-sex">{tx("Sex", "الجنس")}</label>
                <select
                  id="patient-edit-sex"
                  className="h-9 w-full rounded-lg border bg-transparent px-3 text-sm"
                  value={editSex}
                  onChange={(event) => setEditSex(event.target.value)}
                >
                  <option value="">{tx("Not provided", "غير محدد")}</option>
                  <option value="female">{tx("Female", "أنثى")}</option>
                  <option value="male">{tx("Male", "ذكر")}</option>
                  <option value="other">{tx("Other", "آخر")}</option>
                  <option value="prefer_not_to_say">{tx("Prefer not to say", "أفضل عدم الإجابة")}</option>
                </select>
              </div>
              <div className="space-y-1 text-sm">
                <label htmlFor="patient-edit-blood">{tx("Blood type", "فصيلة الدم")}</label>
                <Input
                  id="patient-edit-blood"
                  maxLength={20}
                  placeholder="A+, O−…"
                  value={editBlood}
                  onChange={(event) => setEditBlood(event.target.value)}
                />
              </div>
              <DialogFooter>
                <Button type="button" variant="outline" onClick={() => setEditing(null)}>
                  {tx("Cancel", "إلغاء")}
                </Button>
                <Button type="submit" disabled={saving || !editName.trim()}>
                  {saving ? tx("Saving…", "جارٍ الحفظ…") : tx("Save changes", "حفظ التغييرات")}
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
              <CardTitle>{tx("Registered patients", "المرضى المسجلون")}</CardTitle>
              <CardDescription>
                {total.toLocaleString()} {tx("profiles", "ملفاً")}
              </CardDescription>
            </div>
            <Button variant="outline" onClick={() => void load()} disabled={loading}>
              <RefreshCw className="me-2 size-4" />
              {tx("Refresh", "تحديث")}
            </Button>
          </div>
          <div className="flex flex-col gap-2 sm:flex-row">
            <Input
              value={searchTerm}
              onChange={(e) => setSearchTerm(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") {
                  setPage(1);
                  setQuery(searchTerm);
                }
              }}
              placeholder={tx("Search name or phone…", "ابحث بالاسم أو رقم الهاتف…")}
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
            loadingMessage={tx("Loading patients…", "جارٍ تحميل المرضى…")}
            emptyMessage={tx("No patient profiles found.", "لم يتم العثور على ملفات مرضى.")}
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
