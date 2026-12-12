"use client";

import { type ColumnDef, type RowData, rowSortingFeature, tableFeatures, useTable } from "@tanstack/react-table";
import { cn } from "cn";
import { ArrowDown, ArrowUp, ArrowUpDown } from "lucide-react";

const features = tableFeatures({ rowSortingFeature });

function SortIcon({ direction }: { direction: false | "asc" | "desc" }) {
  if (direction === "asc") return <ArrowUp className="size-3.5" aria-hidden="true" />;
  if (direction === "desc") return <ArrowDown className="size-3.5" aria-hidden="true" />;
  return <ArrowUpDown className="size-3.5 opacity-50" aria-hidden="true" />;
}

export type DataTableColumnDef<TData extends RowData> = ColumnDef<typeof features, TData, unknown>;

type DataTableProps<TData extends RowData> = {
  columns: DataTableColumnDef<TData>[];
  data: TData[];
  loading?: boolean;
  emptyMessage: string;
  loadingMessage: string;
  className?: string;
  sortByLabel?: string;
  sortByPlaceholder?: string;
  sortAscendingLabel?: string;
  sortDescendingLabel?: string;
};

export function DataTable<TData extends RowData>({
  columns,
  data,
  loading = false,
  emptyMessage,
  loadingMessage,
  className,
  sortByLabel = "Sort by",
  sortByPlaceholder = "Sort by…",
  sortAscendingLabel = "Sort ascending",
  sortDescendingLabel = "Sort descending",
}: DataTableProps<TData>) {
  const table = useTable({ features, columns, data });
  const rows = table.getRowModel().rows;
  const sortableColumns = table.getAllLeafColumns().filter((column) => column.getCanSort());
  const sortedColumn = sortableColumns.find((column) => column.getIsSorted());

  return (
    <div className={cn("w-full", className)} aria-busy={loading}>
      <div className="bg-card overflow-hidden rounded-xl border">
        {sortableColumns.length > 0 ? (
          <div className="bg-muted/30 flex items-center gap-2 border-b px-3 py-2.5 sm:hidden">
            <label className="text-muted-foreground min-w-0 flex-1 text-xs font-medium">
              <span className="sr-only">{sortByLabel}</span>
              <select
                aria-label={sortByLabel}
                className="bg-background text-foreground focus-visible:ring-ring min-h-10 w-full rounded-lg border px-3 text-sm outline-none focus-visible:ring-2"
                value={sortedColumn?.id ?? ""}
                onChange={(event) => {
                  const column = sortableColumns.find((item) => item.id === event.target.value);
                  if (column) column.toggleSorting(false);
                  else table.resetSorting();
                }}
              >
                <option value="">{sortByPlaceholder}</option>
                {sortableColumns.map((column) => (
                  <option key={column.id} value={column.id}>
                    {typeof column.columnDef.header === "string" ? column.columnDef.header : column.id}
                  </option>
                ))}
              </select>
            </label>
            <button
              type="button"
              className="bg-background text-foreground hover:bg-accent focus-visible:ring-ring inline-flex size-10 shrink-0 items-center justify-center rounded-lg border outline-none focus-visible:ring-2 disabled:cursor-not-allowed disabled:opacity-40"
              aria-label={sortedColumn?.getIsSorted() === "asc" ? sortDescendingLabel : sortAscendingLabel}
              disabled={!sortedColumn}
              onClick={() => sortedColumn?.toggleSorting(sortedColumn.getIsSorted() === "asc")}
            >
              <SortIcon direction={sortedColumn?.getIsSorted() ?? false} />
            </button>
          </div>
        ) : null}
        <table className="w-full border-collapse text-sm">
          <thead className="bg-muted/50 text-muted-foreground hidden sm:table-header-group">
            {table.getHeaderGroups().map((group) => (
              <tr key={group.id} className="border-b">
                {group.headers.map((header) => {
                  const sorted = header.column.getIsSorted();
                  let ariaSort: "ascending" | "descending" | "none" = "none";
                  if (sorted === "asc") ariaSort = "ascending";
                  else if (sorted === "desc") ariaSort = "descending";
                  let content = null;
                  if (!header.isPlaceholder && header.column.getCanSort()) {
                    content = (
                      <button
                        type="button"
                        className="hover:text-foreground focus-visible:ring-ring inline-flex min-h-9 items-center gap-2 rounded-md text-start outline-none focus-visible:ring-2"
                        onClick={header.column.getToggleSortingHandler()}
                        aria-label={`${sortByLabel} ${String(header.column.columnDef.header ?? header.id)}`}
                      >
                        <table.FlexRender header={header} />
                        <SortIcon direction={sorted} />
                      </button>
                    );
                  } else if (!header.isPlaceholder) {
                    content = <table.FlexRender header={header} />;
                  }
                  return (
                    <th
                      key={header.id}
                      scope="col"
                      aria-sort={ariaSort}
                      className="h-11 px-4 text-start align-middle font-medium"
                    >
                      {content}
                    </th>
                  );
                })}
              </tr>
            ))}
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr
                key={row.id}
                className="mb-3 block rounded-xl border last:mb-0 sm:mb-0 sm:table-row sm:rounded-none sm:border-0 sm:border-b"
              >
                {row.getAllCells().map((cell) => {
                  const header = cell.column.columnDef.header;
                  const label = typeof header === "string" ? header : cell.column.id;
                  return (
                    <td
                      key={cell.id}
                      className="flex items-start justify-between gap-4 border-b px-3 py-3 last:border-0 sm:table-cell sm:border-b sm:px-4 sm:py-3"
                    >
                      <span className="text-muted-foreground shrink-0 text-xs font-medium sm:hidden">{label}</span>
                      <span className="min-w-0 text-end sm:text-start">
                        <table.FlexRender cell={cell} />
                      </span>
                    </td>
                  );
                })}
              </tr>
            ))}
          </tbody>
        </table>
        {loading && rows.length === 0 ? (
          <p className="text-muted-foreground px-4 py-10 text-center text-sm" role="status">
            {loadingMessage}
          </p>
        ) : null}
        {!loading && rows.length === 0 ? (
          <p className="text-muted-foreground px-4 py-10 text-center text-sm">{emptyMessage}</p>
        ) : null}
      </div>
    </div>
  );
}
