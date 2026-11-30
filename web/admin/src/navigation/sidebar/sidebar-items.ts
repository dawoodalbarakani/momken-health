import {
  Activity,
  ClipboardList,
  FileClock,
  LayoutDashboard,
  type LucideIcon,
  Pill,
  ShieldCheck,
  UserRound,
  Users,
} from "lucide-react";

export type NavBadge = "new" | "updated" | "soon";
export interface NavSubItem {
  id: string;
  title: string;
  url: string;
  icon?: LucideIcon;
  badge?: NavBadge;
  disabled?: boolean;
  newTab?: boolean;
}
interface NavItemBase {
  id: string;
  title: string;
  icon?: LucideIcon;
  badge?: NavBadge;
  disabled?: boolean;
  newTab?: boolean;
}
export interface NavMainLinkItem extends NavItemBase {
  url: string;
  subItems?: never;
}
export interface NavMainParentItem extends NavItemBase {
  subItems: NavSubItem[];
}
export type NavMainItem = NavMainLinkItem | NavMainParentItem;
export interface NavGroup {
  id: number;
  label?: string;
  items: NavMainItem[];
}
export const sidebarItems: NavGroup[] = [
  {
    id: 1,
    label: "Platform",
    items: [
      { id: "overview", title: "Overview", url: "/dashboard/overview", icon: LayoutDashboard },
      { id: "patients", title: "Patients", url: "/dashboard/patients", icon: UserRound },
      { id: "users", title: "Users & access", url: "/dashboard/users", icon: Users },
      { id: "audit", title: "Audit log", url: "/dashboard/audit-log", icon: FileClock },
    ],
  },
  {
    id: 2,
    label: "Drug catalog",
    items: [
      { id: "sources", title: "Reference sources", url: "/dashboard/drug-sources", icon: ShieldCheck },
      { id: "imports", title: "Import reviews", url: "/dashboard/drug-imports", icon: ClipboardList, badge: "updated" },
    ],
  },
  {
    id: 3,
    label: "Operations",
    items: [
      { id: "catalog", title: "Medicine catalog", url: "/dashboard/drug-imports", icon: Pill },
      { id: "activity", title: "Platform activity", url: "/dashboard/audit-log", icon: Activity },
    ],
  },
];
