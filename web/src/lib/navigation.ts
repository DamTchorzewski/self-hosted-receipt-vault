import type { Component } from "vue";
import {
  FolderClosed,
  House,
  Inbox,
  ReceiptText,
  ScrollText,
  Search,
  Settings,
  Shield,
} from "lucide-vue-next";

export interface NavEntry {
  name: string;
  label: string;
  path: string;
  icon: Component;
  /** Only for the administrator of the instance. */
  admin?: boolean;
  /**
   * Left out of the desktop sidebar, as in the concept: search is in the header, the inbox behind "Scan receipt".
   * The phone's account sheet still lists it.
   */
  sidebar?: false;
}

/** The sections of the app, in the order and with the icons of the concept's sidebar. */
export const NAVIGATION: NavEntry[] = [
  { name: "overview", label: "Overview", path: "/", icon: House },
  { name: "items", label: "Items", path: "/items", icon: FolderClosed },
  { name: "documents", label: "Documents", path: "/documents", icon: ReceiptText },
  { name: "warranties", label: "Warranties", path: "/warranties", icon: Shield },
  { name: "inbox", label: "Inbox", path: "/inbox", icon: Inbox, sidebar: false },
  { name: "search", label: "Search", path: "/search", icon: Search, sidebar: false },
  { name: "system", label: "System and logs", path: "/system", icon: ScrollText, admin: true },
  { name: "settings", label: "Settings", path: "/settings", icon: Settings },
];

/** The phone's tab bar, in the order of the concept: Overview, Items, Documents (with the inbox), Warranties. */
export const TABS: NavEntry[] = ["overview", "items", "documents", "warranties"].map((name) =>
  NAVIGATION.find((entry) => entry.name === name)!,
);
