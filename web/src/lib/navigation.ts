import type { Component } from "vue";
import {
  CalendarClock,
  FileText,
  Inbox,
  LayoutDashboard,
  Package,
  Search,
  ServerCog,
  Settings,
} from "lucide-vue-next";

export interface NavEntry {
  name: string;
  label: string;
  path: string;
  icon: Component;
  /** Only for the administrator of the instance. */
  admin?: boolean;
}

/** The sections of the app, in the order of the sidebar. */
export const NAVIGATION: NavEntry[] = [
  { name: "overview", label: "Overview", path: "/", icon: LayoutDashboard },
  { name: "inbox", label: "Inbox", path: "/inbox", icon: Inbox },
  { name: "documents", label: "Documents", path: "/documents", icon: FileText },
  { name: "items", label: "Items", path: "/items", icon: Package },
  {
    name: "warranties",
    label: "Warranties",
    path: "/warranties",
    icon: CalendarClock,
  },
  { name: "search", label: "Search", path: "/search", icon: Search },
  { name: "system", label: "System and logs", path: "/system", icon: ServerCog, admin: true },
  { name: "settings", label: "Settings", path: "/settings", icon: Settings },
];

/** The phone's tab bar, in the order of the concept: Overview, Items, Documents (with the inbox), Warranties. */
export const TABS: NavEntry[] = ["overview", "items", "documents", "warranties"].map((name) =>
  NAVIGATION.find((entry) => entry.name === name)!,
);
