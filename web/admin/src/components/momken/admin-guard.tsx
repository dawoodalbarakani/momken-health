"use client";
import { useEffect, useState } from "react";

import { usePathname, useRouter } from "next/navigation";

import { api, clearAdminToken, getAdminToken } from "@/lib/momken/api";
export function AdminGuard({ children }: Readonly<{ children: React.ReactNode }>) {
  const router = useRouter();
  const pathname = usePathname();
  const [ready, setReady] = useState(false);
  const [demo, setDemo] = useState(false);
  useEffect(() => {
    let alive = true;
    if (!getAdminToken()) {
      router.replace(`/admin-login?next=${encodeURIComponent(pathname)}`);
      return;
    }
    api<{ user_id: string; roles: string[] }>("/v1/me")
      .then((user) => {
        const isAdmin = user.roles?.includes("platform_admin") ?? false;
        const isDemo = user.roles?.includes("demo_agent") ?? false;
        if (!isAdmin && !isDemo) {
          clearAdminToken();
          sessionStorage.removeItem("momken_demo_agent");
          window.dispatchEvent(new Event("momken-admin-role-change"));
          router.replace("/admin-login?reason=forbidden");
          return;
        }
        if (isDemo && !isAdmin) {
          sessionStorage.setItem("momken_demo_agent", "1");
          window.dispatchEvent(new Event("momken-admin-role-change"));
          setDemo(true);
          if (process.env.NEXT_PUBLIC_MOMKEN_ENV !== "development" && pathname !== "/dashboard/overview") {
            router.replace("/dashboard/overview");
            return;
          }
        } else {
          sessionStorage.removeItem("momken_demo_agent");
          window.dispatchEvent(new Event("momken-admin-role-change"));
          setDemo(false);
        }
        if (alive) setReady(true);
      })
      .catch(() => {
        clearAdminToken();
        sessionStorage.removeItem("momken_demo_agent");
        window.dispatchEvent(new Event("momken-admin-role-change"));
        router.replace("/admin-login?reason=session");
      });
    return () => {
      alive = false;
    };
  }, [pathname, router]);
  if (!ready)
    return (
      <div className="text-muted-foreground flex min-h-[60vh] items-center justify-center text-sm">
        جارٍ التحقق من الجلسة… / Verifying session…
      </div>
    );
  return (
    <>
      {demo && (
        <div className="mx-4 mt-4 rounded-lg border border-blue-500/30 bg-blue-500/5 px-4 py-3 text-sm" role="status">
          جلسة تجريبية للقراءة فقط — الخادم يمنع جميع عمليات الإضافة والتعديل والحذف.
        </div>
      )}
      {children}
    </>
  );
}
