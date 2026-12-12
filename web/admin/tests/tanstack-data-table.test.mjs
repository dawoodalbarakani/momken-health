import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

const component = readFileSync(new URL("../src/components/data-table.tsx", import.meta.url), "utf8");

test("shared admin data table is powered by TanStack Table v9", () => {
  assert.match(component, /useTable/);
  assert.match(component, /tableFeatures/);
  assert.match(component, /rowSortingFeature/);
});

test("shared data table supports mobile labels, loading and empty states", () => {
  assert.match(component, /sm:hidden/);
  assert.match(component, /loading/);
  assert.match(component, /emptyMessage/);
});

test("shared data table exposes accessible sortable column controls", () => {
  assert.match(component, /aria-sort/);
  assert.match(component, /aria-label/);
});

test("patient, user, audit and drug-import directories share the TanStack table implementation", () => {
  const patients = readFileSync(new URL("../src/app/(main)/dashboard/patients/page.tsx", import.meta.url), "utf8");
  const audit = readFileSync(new URL("../src/app/(main)/dashboard/audit-log/page.tsx", import.meta.url), "utf8");
  const users = readFileSync(new URL("../src/app/(main)/dashboard/users/page.tsx", import.meta.url), "utf8");
  const imports = readFileSync(new URL("../src/app/(main)/dashboard/drug-imports/page.tsx", import.meta.url), "utf8");
  assert.match(patients, /<DataTable/);
  assert.match(audit, /<DataTable/);
  assert.match(users, /<DataTable/);
  assert.match(imports, /<DataTable/);
  assert.match(patients, /DataTableColumnDef/);
  assert.match(audit, /DataTableColumnDef/);
  assert.match(users, /DataTableColumnDef/);
  assert.match(imports, /DataTableColumnDef/);
});

test("mobile users can choose a sortable column and reverse its direction", () => {
  assert.match(component, /aria-label=.*Sort/);
  assert.match(component, /getAllLeafColumns/);
  assert.match(component, /toggleSorting/);
  assert.match(component, /sm:hidden/);
  assert.match(component, /sortByLabel/);
  assert.match(component, /sortAscendingLabel/);
  assert.match(component, /sortDescendingLabel/);
});
