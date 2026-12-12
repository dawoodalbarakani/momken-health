import { normalizeListResponse } from "../src/lib/momken/list-response.ts";
import assert from "node:assert/strict";
import test from "node:test";

test("normalizes a paginated response with a missing total", () => {
  assert.deepEqual(normalizeListResponse({ items: [{ id: "p1" }] }), {
    items: [{ id: "p1" }],
    total: 1,
    page: 1,
    page_size: 50,
  });
});

test("normalizes an absent or malformed response without throwing", () => {
  assert.deepEqual(normalizeListResponse(undefined), {
    items: [],
    total: 0,
    page: 1,
    page_size: 50,
  });
});

test("does not accept non-finite totals", () => {
  assert.equal(normalizeListResponse({ items: [], total: Number.NaN }).total, 0);
});
