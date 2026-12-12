"use client";

import { useEffect, useState } from "react";

import { useRouter } from "next/navigation";

import { Activity, ArrowRight, Bot, Languages, ShieldCheck } from "lucide-react";

import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { api, setAdminToken } from "@/lib/momken/api";

type Locale = "ar" | "en";
const copy = {
  ar: {
    title: "ممكن هيلث",
    subtitle: "دخول آمن لمسؤولي المنصة",
    description: "سجّل الدخول برقم هاتف المسؤول المسجّل. يقتصر الوصول على حسابات مسؤولي المنصة.",
    phone: "رقم الهاتف",
    code: "رمز التحقق لمرة واحدة",
    send: "إرسال رمز التحقق",
    verify: "تحقق ومتابعة",
    change: "تغيير رقم الهاتف",
    secure: "محمي بواسطة هوية ممكن هيلث ونظام الصلاحيات.",
    demo: "دخول وكيل الذكاء الاصطناعي التجريبي",
    demoDesc: "جلسة تجريبية لوكيل الذكاء الاصطناعي، متاحة في بيئة التطوير.",
    sending: "جارٍ الإرسال…",
    checking: "جارٍ التحقق…",
    agent: "جارٍ فتح جلسة الوكيل…",
    language: "English",
    adminOnly: "هذا الحساب لا يملك صلاحية مسؤول المنصة.",
  },
  en: {
    title: "Momken Health",
    subtitle: "Secure administrator access",
    description: "Sign in with your registered administrator phone. Access is restricted to platform administrators.",
    phone: "Phone number",
    code: "One-time verification code",
    send: "Send verification code",
    verify: "Verify and continue",
    change: "Change phone number",
    secure: "Protected by Momken Health identity and role-based access control.",
    demo: "Demo AI agent login",
    demoDesc: "Development-only demo session for the AI agent.",
    sending: "Sending…",
    checking: "Verifying…",
    agent: "Opening demo agent session…",
    language: "العربية",
    adminOnly: "This account does not have the platform administrator role.",
  },
};

export default function AdminLoginPage() {
  const router = useRouter();
  const [locale, setLocale] = useState<Locale>("ar");
  const [phone, setPhone] = useState("+967");
  const [code, setCode] = useState("");
  const [requested, setRequested] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const t = copy[locale];

  useEffect(() => {
    const saved = window.localStorage.getItem("momken_locale");
    if (saved === "ar" || saved === "en") setLocale(saved);
  }, []);

  function changeLocale(next: Locale) {
    setLocale(next);
    window.localStorage.setItem("momken_locale", next);
    document.documentElement.lang = next;
    document.documentElement.dir = next === "ar" ? "rtl" : "ltr";
  }

  async function requestCode() {
    setBusy(true);
    setError("");
    try {
      await api("/v1/auth/otp/request", { method: "POST", body: JSON.stringify({ phone }) });
      setRequested(true);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not request a code");
    } finally {
      setBusy(false);
    }
  }

  async function verify() {
    setBusy(true);
    setError("");
    try {
      const result = await api<{ access_token: string }>("/v1/auth/otp/verify", {
        method: "POST",
        body: JSON.stringify({ phone, code }),
      });
      setAdminToken(result.access_token);
      const me = await api<{ roles: string[] }>("/v1/me");
      if (!me.roles.includes("platform_admin")) {
        sessionStorage.removeItem("momken_admin_token");
        throw new Error(t.adminOnly);
      }
      router.replace("/dashboard/overview");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Sign-in failed");
    } finally {
      setBusy(false);
    }
  }

  async function demoAgentLogin() {
    setBusy(true);
    setError("");
    try {
      const result = await api<{ access_token: string }>("/v1/auth/demo-agent", {
        method: "POST",
        body: JSON.stringify({}),
      });
      setAdminToken(result.access_token);
      const me = await api<{ roles: string[] }>("/v1/me");
      if (!me.roles.includes("demo_agent") || me.roles.includes("platform_admin")) {
        sessionStorage.removeItem("momken_admin_token");
        throw new Error("Invalid demo-agent role");
      }
      sessionStorage.setItem("momken_demo_agent", "1");
      router.replace("/dashboard/overview");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Demo login is unavailable");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main
      dir={locale === "ar" ? "rtl" : "ltr"}
      lang={locale}
      className="bg-muted/30 flex min-h-svh items-center justify-center p-4"
    >
      <Card className="border-border/70 w-full max-w-md shadow-sm">
        <CardHeader className="space-y-4">
          <div className="flex items-center justify-between">
            <div className="bg-primary text-primary-foreground flex size-12 items-center justify-center rounded-2xl">
              <Activity className="size-6" />
            </div>
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="min-h-11"
              onClick={() => changeLocale(locale === "ar" ? "en" : "ar")}
            >
              <Languages className="me-2 size-4" />
              {t.language}
            </Button>
          </div>
          <div>
            <CardTitle className="text-2xl">{t.title}</CardTitle>
            <CardDescription className="mt-1">{t.subtitle}</CardDescription>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="bg-muted/40 flex items-start gap-3 rounded-lg border p-3 text-sm">
            <ShieldCheck className="mt-0.5 size-4 shrink-0" />
            <p>{t.description}</p>
          </div>
          <div className="space-y-2">
            <Label htmlFor="phone">{t.phone}</Label>
            <Input
              id="phone"
              className="min-h-11"
              inputMode="tel"
              autoComplete="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="+967…"
              disabled={requested}
            />
          </div>
          {requested && (
            <div className="space-y-2">
              <Label htmlFor="code">{t.code}</Label>
              <Input
                id="code"
                className="min-h-11"
                inputMode="numeric"
                autoComplete="one-time-code"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                placeholder="••••••"
                maxLength={8}
              />
            </div>
          )}
          {error && (
            <p role="alert" className="text-destructive text-sm">
              {error}
            </p>
          )}
          {!requested ? (
            <Button className="min-h-11 w-full" onClick={requestCode} disabled={busy || phone.trim().length < 8}>
              {busy ? t.sending : t.send}
              <ArrowRight className="ms-2 size-4" />
            </Button>
          ) : (
            <div className="space-y-2">
              <Button className="min-h-11 w-full" onClick={verify} disabled={busy || code.trim().length < 4}>
                {busy ? t.checking : t.verify}
              </Button>
              <Button
                className="min-h-11 w-full"
                variant="ghost"
                onClick={() => {
                  setRequested(false);
                  setCode("");
                }}
              >
                {t.change}
              </Button>
            </div>
          )}
          {process.env.NEXT_PUBLIC_MOMKEN_ENV === "development" && (
            <>
              <div className="relative py-1">
                <div className="absolute inset-0 flex items-center">
                  <span className="w-full border-t" />
                </div>
                <div className="relative flex justify-center">
                  <span className="bg-card text-muted-foreground px-2 text-xs">—</span>
                </div>
              </div>
              <Button className="min-h-11 w-full" variant="outline" onClick={demoAgentLogin} disabled={busy}>
                <Bot className="me-2 size-4" />
                {busy ? t.agent : t.demo}
              </Button>
              <p className="text-muted-foreground text-center text-xs">{t.demoDesc}</p>
            </>
          )}
          <p className="text-muted-foreground text-center text-xs">{t.secure}</p>
        </CardContent>
      </Card>
    </main>
  );
}
