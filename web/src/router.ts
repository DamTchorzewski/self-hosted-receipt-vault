import type { QueryClient } from "@tanstack/vue-query";
import { createRouter, createWebHistory, type RouteRecordRaw } from "vue-router";
import { ME_KEY, fetchMe } from "@/api/account";
import AppShell from "@/layouts/AppShell.vue";
import AuthLayout from "@/layouts/AuthLayout.vue";
import SectionPage from "@/pages/SectionPage.vue";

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
    component: SectionPage,
    props: {
      title: "Inbox",
      lead: "New receipts and documents wait here until you confirm what was read from them.",
      emptyTitle: "Nothing waiting for you",
      emptyBody:
        "Drop a photo or a PDF of a receipt here and OwnLedger reads the shop, the date and the total for you to confirm.",
    },
    meta: { title: "Inbox" },
  },
  {
    path: "documents",
    name: "documents",
    component: SectionPage,
    props: {
      title: "Documents",
      lead: "Every receipt, invoice, manual and warranty card you have filed.",
      emptyTitle: "No documents yet",
      emptyBody:
        "Confirmed receipts and invoices are filed here, searchable by shop, amount, tag and the text on them.",
    },
    meta: { title: "Documents" },
  },
  {
    path: "items",
    name: "items",
    component: SectionPage,
    props: {
      title: "Items",
      lead: "The things you own and what each of them really costs.",
      emptyTitle: "No items yet",
      emptyBody:
        "An item gathers its purchase, services, parts and insurance, and shows its cost per month and what it is worth today.",
    },
    meta: { title: "Items" },
  },
  {
    path: "warranties",
    name: "warranties",
    component: SectionPage,
    props: {
      title: "Warranties",
      lead: "Warranty, statutory warranty, insurance and inspection dates on one calendar.",
      emptyTitle: "No dates to watch",
      emptyBody:
        "When a receipt carries a warranty period, its end date appears here and you are reminded before it passes.",
    },
    meta: { title: "Warranties" },
  },
  {
    path: "search",
    name: "search",
    component: SectionPage,
    props: {
      title: "Search",
      lead: "Find a document by its text, or describe what you are looking for.",
      emptyTitle: "Nothing to search yet",
      emptyBody:
        "Search reads the text of every document and understands questions like “the drill I bought last spring”.",
    },
    meta: { title: "Search" },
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
