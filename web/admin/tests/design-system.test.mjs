import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";

const css = await readFile(new URL("../src/app/globals.css", import.meta.url), "utf8");
const layout = await readFile(new URL("../src/app/(main)/dashboard/layout.tsx", import.meta.url), "utf8");
const login = await readFile(new URL("../src/app/admin-login/page.tsx", import.meta.url), "utf8");
const guard = await readFile(new URL("../src/components/momken/admin-guard.tsx", import.meta.url), "utf8");
const sidebar = await readFile(
  new URL("../src/app/(main)/dashboard/_components/sidebar/app-sidebar.tsx", import.meta.url),
  "utf8",
);

test("default Momken palette uses a calm clinical teal instead of neutral monochrome", () => {
  assert.match(css, /--primary:\s*oklch\(0\.4[0-9]/);
  assert.match(css, /--sidebar-primary:\s*oklch\(0\.4[0-9]/);
});

test("dashboard chrome accounts for mobile safe areas and sticky navigation", () => {
  assert.match(css, /env\(safe-area-inset-bottom\)/);
  assert.match(css, /position: sticky;[\s\S]*?top: 0;/);
  assert.match(css, /backdrop-filter: blur\(14px\)/);
});

test("interactive dashboard elements keep visible keyboard focus and reduced motion support", () => {
  assert.match(css, /:focus-visible/);
  assert.match(css, /prefers-reduced-motion:\s*reduce/);
  assert.match(css, /sidebar-menu-button[\s\S]*?min-height: 2\.75rem/);
  assert.match(css, /data-active="true"/);
});

test("dashboard content uses compact mobile spacing and progressively expands on larger screens", () => {
  assert.match(layout, /px-4/);
  assert.match(layout, /md:p-6/);
  assert.match(layout, /xl:p-8/);
});

test("admin login controls meet the 44px mobile touch-target baseline", () => {
  assert.match(login, /min-h-11/);
  assert.match(login, /className="min-h-11 w-full"/);
});

test("demo agent access is explicitly gated by the deployment environment, not NODE_ENV", () => {
  assert.match(guard, /NEXT_PUBLIC_MOMKEN_ENV/);
  assert.match(sidebar, /NEXT_PUBLIC_MOMKEN_ENV/);
  assert.doesNotMatch(guard, /process\.env\.NODE_ENV/);
  assert.doesNotMatch(sidebar, /process\.env\.NODE_ENV/);
});

test("demo agent login control is only rendered in an explicitly marked development build", () => {
  assert.match(login, /NEXT_PUBLIC_MOMKEN_ENV === "development"/);
});

test("demo-agent sessions hide every mutation control in administration pages", async () => {
  const [users, patients, imports, sources, demoHook] = await Promise.all([
    readFile(new URL("../src/app/(main)/dashboard/users/page.tsx", import.meta.url), "utf8"),
    readFile(new URL("../src/app/(main)/dashboard/patients/page.tsx", import.meta.url), "utf8"),
    readFile(new URL("../src/app/(main)/dashboard/drug-imports/page.tsx", import.meta.url), "utf8"),
    readFile(new URL("../src/app/(main)/dashboard/drug-sources/page.tsx", import.meta.url), "utf8"),
    readFile(new URL("../src/lib/momken/use-demo-agent.ts", import.meta.url), "utf8"),
  ]);
  assert.match(demoHook, /momken_demo_agent/);
  assert.match(users, /useDemoAgent/);
  assert.match(patients, /useDemoAgent/);
  assert.match(imports, /useDemoAgent/);
  assert.match(sources, /useDemoAgent/);
  assert.match(users, /!demoAgent/);
  assert.match(patients, /!demoAgent/);
  assert.match(imports, /!demoAgent/);
  assert.match(sources, /!demoAgent/);
});
