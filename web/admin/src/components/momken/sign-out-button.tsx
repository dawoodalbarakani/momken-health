"use client";
import { useRouter } from "next/navigation";

import { LogOut } from "lucide-react";

import { Button } from "@/components/ui/button";
import { clearAdminToken } from "@/lib/momken/api";
export function SignOutButton() {
  const router = useRouter();
  return (
    <Button
      size="sm"
      variant="ghost"
      onClick={() => {
        clearAdminToken();
        router.replace("/admin-login");
      }}
    >
      <LogOut className="me-2 size-4" />
      Sign out
    </Button>
  );
}
