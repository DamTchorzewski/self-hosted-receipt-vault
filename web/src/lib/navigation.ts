import type { Component } from "vue";
import {
  CalendarClock,
  FileText,
  Inbox,
  LayoutDashboard,
  Package,
  Search,
  Settings,
} from "lucide-vue-next";

export interface NavEntry {
  name: string;
  label: string;
  path: string;
  icon: Component;
  /** Shown in the phone's bottom bar (the rest is reached from the command palette and the menu). */
  primary: boolean;
}

/** The sections of the app, in the order of the sidebar. */
export const NAVIGATION: NavEntry[] = [
  { name: "overview", label: "Overview", path: "/", icon: LayoutDashboard, primary: true },
  { name: "inbox", label: "Inbox", path: "/inbox", icon: Inbox, primary: true },
  { name: "documents", label: "Documents", path: "/documents", icon: FileText, primary: false },
  { name: "items", label: "Items", path: "/items", icon: Package, primary: true },
  {
    name: "warranties",
    label: "Warranties",
    path: "/warranties",
    icon: CalendarClock,
    primary: true,
  },
  { name: "search", label: "Search", path: "/search", icon: Search, primary: false },
  { name: "settings", label: "Settings", path: "/settings", icon: Settings, primary: false },
];
