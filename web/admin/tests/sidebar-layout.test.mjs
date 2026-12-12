import { getSidebarGroups, getSidebarSide } from "../src/navigation/sidebar/sidebar-layout.ts";
import assert from "node:assert/strict";
import test from "node:test";

const groups = [
  { id: 1, items: [{ id: "overview" }, { id: "patients" }] },
  { id: 2, items: [{ id: "users" }] },
];
test("Arabic sidebar is right and English sidebar is left", () => {
  assert.equal(getSidebarSide("ar"), "right");
  assert.equal(getSidebarSide("en"), "left");
});
test("administrator sees every navigation group", () => {
  assert.deepEqual(getSidebarGroups(groups, false), groups);
});
test("demo agent sees overview only", () => {
  assert.deepEqual(getSidebarGroups(groups, true), [{ id: 1, items: [{ id: "overview" }] }]);
});
