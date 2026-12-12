export type NormalizedListResponse<T> = {
  items: T[];
  total: number;
  page: number;
  page_size: number;
};

export function normalizeListResponse<T>(value: unknown, fallbackPageSize = 50): NormalizedListResponse<T> {
  const response = value && typeof value === "object" ? (value as Record<string, unknown>) : {};
  const items = Array.isArray(response.items) ? (response.items as T[]) : [];
  const total =
    typeof response.total === "number" && Number.isSafeInteger(response.total) && response.total >= 0
      ? response.total
      : items.length;
  const page =
    typeof response.page === "number" && Number.isSafeInteger(response.page) && response.page > 0 ? response.page : 1;
  const pageSize =
    typeof response.page_size === "number" && Number.isSafeInteger(response.page_size) && response.page_size > 0
      ? response.page_size
      : fallbackPageSize;

  return { items, total, page, page_size: pageSize };
}
