"use client";

import { useEffect, useState } from "react";

export type MomkenLocale = "ar" | "en";
export function useMomkenLocale() {
  const [locale, setLocale] = useState<MomkenLocale>("ar");
  useEffect(() => {
    const sync = () => {
      const next = localStorage.getItem("momken_locale") === "en" ? "en" : "ar";
      setLocale(next);
      document.documentElement.lang = next;
      document.documentElement.dir = next === "ar" ? "rtl" : "ltr";
    };
    sync();
    window.addEventListener("momken-locale-change", sync);
    window.addEventListener("storage", sync);
    return () => {
      window.removeEventListener("momken-locale-change", sync);
      window.removeEventListener("storage", sync);
    };
  }, []);
  return { locale, isArabic: locale === "ar" } as const;
}
