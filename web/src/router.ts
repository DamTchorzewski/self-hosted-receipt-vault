import type { QueryClient } from "@tanstack/vue-query";
import { createRouter, createWebHistory, type RouteRecordRaw } from "vue-router";
import { ME_KEY, fetchMe } from "@/api/account";
import AppShell from "@/layouts/AppShell.vue";
import AuthLayout from "@/layouts/AuthLayout.vue";

const sections: RouteRecordRaw[] = [
  {
    path: "",
    name: "overview",
    component: () => import("@/pages/overview/OverviewPage.vue"),
    meta: { title: "Overview" },
  },
  {
    path: "inbox",
    name: "inbox",
    component: () => import("@/pages/inbox/InboxPage.vue"),
    meta: { title: "Inbox" },
  },
  {
    path: "documents",
    name: "documents",
    component: () => import("@/pages/documents/DocumentsPage.vue"),
    meta: { title: "Documents" },
  },
  {
    path: "documents/:id",
    name: "document",
    component: () => import("@/pages/documents/DocumentPage.vue"),
    meta: { title: "Document" },
  },
  {
    path: "items",
    name: "items",
    component: () => import("@/pages/items/ItemsPage.vue"),
    meta: { title: "Items" },
  },
  {
    path: "items/new",
    name: "item-new",
    component: () => import("@/pages/items/ItemFormPage.vue"),
    meta: { title: "Add an item" },
  },
  {
    path: "items/:id",
    name: "item",
    component: () => import("@/pages/items/ItemPage.vue"),
    // On a phone the item page has its own top bar (back, name, share, actions) instead of the app's header.
    meta: { title: "Item", phoneBare: true },
  },
  {
    path: "items/:id/edit",
    name: "item-edit",
    component: () => import("@/pages/items/ItemFormPage.vue"),
    meta: { title: "Change the item" },
  },
  {
    path: "warranties",
    name: "warranties",
    component: () => import("@/pages/warranties/WarrantiesPage.vue"),
    meta: { title: "Warranties" },
  },
  {
    path: "search",
    name: "search",
    component: () => import("@/pages/search/SearchPage.vue"),
    meta: { title: "Search" },
  },
  {
    path: "system",
    name: "system",
    component: () => import("@/pages/system/SystemPage.vue"),
    meta: { title: "System and logs" },
  },
  {
    path: "settings",
    name: "settings",
    component: () => import("@/pages/settings/SettingsPage.vue"),
    meta: { title: "Settings" },
  },
];

/** Pages for someone who is not signed in; `public` skips the sign-in check. */
const entry: RouteRecordRaw[] = [
  {
    path: "/sign-in",
    name: "sign-in",
    component: () => import("@/pages/auth/SignInPage.vue"),
    meta: { title: "Sign in", public: true, guestOnly: true },
  },
  {
    path: "/sign-up",
    name: "sign-up",
    component: () => import("@/pages/auth/SignUpPage.vue"),
    meta: { title: "Create an account", public: true, guestOnly: true },
  },
  {
    path: "/unreachable",
    name: "unreachable",
    component: () => import("@/pages/UnreachablePage.vue"),
    meta: { title: "Server not reachable", public: true },
  },
  {
    path: "/invite/:token",
    name: "invite",
    component: () => import("@/pages/auth/InvitePage.vue"),
    meta: { title: "Invitation", public: true },
  },
];

export const routes: RouteRecordRaw[] = [
  {
    // The phone's full-screen scan, outside the app's frame.
    path: "/scan",
    name: "scan",
    component: () => import("@/pages/scan/ScanPage.vue"),
    meta: { title: "Scan receipt" },
  },
  { path: "/", component: AppShell, children: sections },
  { path: "/", component: AuthLayout, children: entry },
  {
    path: "/:pathMatch(.*)*",
    component: AppShell,
    children: [
      {
        path: "",
        name: "not-found",
        component: () => import("@/pages/NotFoundPage.vue"),
        meta: { title: "Not found" },
      },
    ],
  },
];

export const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
});

/**
 * Signed-out visitors go to the sign-in page (and come back afterwards); signed-in ones skip it. The answer of
 * `/api/me` is cached by TanStack Query, so this asks the API once, not on every navigation.
 */
export function installAuthGuard(queryClient: QueryClient): void {
  router.beforeEach(async (to) => {
    if (to.name === "not-found") return true;
    const me = await queryClient.fetchQuery({
      queryKey: ME_KEY,
      queryFn: fetchMe,
      staleTime: 60_000,
    });
    if (!me && !to.meta.public) {
      return { name: "sign-in", query: to.fullPath === "/" ? {} : { next: to.fullPath } };
    }
    if (me && to.meta.guestOnly) return "/";
    return true;
  });
}

router.afterEach((to) => {
  const title = typeof to.meta.title === "string" ? to.meta.title : undefined;
  document.title = title ? `${title} – OwnLedger` : "OwnLedger";
});
