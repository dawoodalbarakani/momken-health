"use client";
import { useEffect, useState } from "react";

import { Languages } from "lucide-react";

import { Button } from "@/components/ui/button";

type Locale = "ar" | "en";
export function LocaleToggle() {
  const [locale, setLocale] = useState<Locale>("ar");
  useEffect(() => {
    const saved = localStorage.getItem("momken_locale");
    const next = saved === "en" ? "en" : "ar";
    setLocale(next);
    document.documentElement.lang = next;
    document.documentElement.dir = next === "ar" ? "rtl" : "ltr";
    window.dispatchEvent(new Event("momken-locale-change"));
  }, []);
  function toggle() {
    const next = locale === "ar" ? "en" : "ar";
    setLocale(next);
    localStorage.setItem("momken_locale", next);
    document.documentElement.lang = next;
    document.documentElement.dir = next === "ar" ? "rtl" : "ltr";
    window.dispatchEvent(new Event("momken-locale-change"));
  }
  return (
    <Button
      type="button"
      variant="ghost"
      size="sm"
      onClick={toggle}
      aria-label={locale === "ar" ? "Switch to English" : "التبديل إلى العربية"}
    >
      <Languages className="me-2 size-4" />
      {locale === "ar" ? "English" : "العربية"}
    </Button>
  );
}
