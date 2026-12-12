"use client";
import { useEffect, useState } from "react";

import Link from "next/link";

import { useShallow } from "zustand/react/shallow";

import { AppLogo } from "@/components/app-logo";
import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
} from "@/components/ui/sidebar";
import { APP_CONFIG } from "@/config/app-config";
import { useMomkenLocale } from "@/lib/momken/use-locale";
import { sidebarItems } from "@/navigation/sidebar/sidebar-items";
import { getSidebarGroups, getSidebarSide } from "@/navigation/sidebar/sidebar-layout";
import { usePreferencesStore } from "@/stores/preferences/preferences-provider";

import { NavMain } from "./nav-main";
export function AppSidebar({ ...props }: React.ComponentProps<typeof Sidebar>) {
  const [demoAgent, setDemoAgent] = useState(false);
  useEffect(() => {
    const syncRole = () => setDemoAgent(sessionStorage.getItem("momken_demo_agent") === "1");
    syncRole();
    window.addEventListener("momken-admin-role-change", syncRole);
    return () => window.removeEventListener("momken-admin-role-change", syncRole);
  }, []);
  const { locale } = useMomkenLocale();
  const { sidebarVariant, sidebarCollapsible, isSynced } = usePreferencesStore(
    useShallow((s) => ({
      sidebarVariant: s.values.sidebar_variant,
      sidebarCollapsible: s.values.sidebar_collapsible,
      isSynced: s.isSynced,
    })),
  );
  const variant = isSynced ? sidebarVariant : props.variant;
  const collapsible = isSynced ? sidebarCollapsible : props.collapsible;
  const items = getSidebarGroups(sidebarItems, demoAgent && process.env.NEXT_PUBLIC_MOMKEN_ENV !== "development");
  return (
    <Sidebar {...props} side={getSidebarSide(locale)} variant={variant} collapsible={collapsible}>
      <SidebarHeader className="border-sidebar-border border-b px-3 py-3">
        <SidebarMenu>
          <SidebarMenuItem>
            <SidebarMenuButton asChild>
              <Link prefetch={false} href="/dashboard/overview">
                <AppLogo />
                <span className="text-base font-semibold">{APP_CONFIG.name}</span>
              </Link>
            </SidebarMenuButton>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarHeader>
      <SidebarContent className="gap-2 px-2 py-4">
        <NavMain items={items} />
      </SidebarContent>
      <SidebarFooter className="border-sidebar-border border-t px-3 pt-3">
        <div className="text-muted-foreground px-3 py-2 text-xs">
          {demoAgent ? "AI Agent · Demo" : "Momken Health · Admin"}
        </div>
      </SidebarFooter>
    </Sidebar>
  );
}
