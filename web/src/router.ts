import { createRouter, createWebHistory, type RouteRecordRaw } from "vue-router";
import AppShell from "@/layouts/AppShell.vue";
import SectionPage from "@/pages/SectionPage.vue";

const sections: RouteRecordRaw[] = [
  {
    path: "",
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
    component: SectionPage,
    props: {
      title: "Settings",
      lead: "Your account, your spaces and who can see them, and where reminders are sent.",
      emptyTitle: "Settings are on their way",
      emptyBody: "Spaces, members and notification channels are set up here.",
    },
    meta: { title: "Settings" },
  },
];

export const routes: RouteRecordRaw[] = [
  { path: "/", component: AppShell, children: sections },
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

router.afterEach((to) => {
  const title = typeof to.meta.title === "string" ? to.meta.title : undefined;
  document.title = title ? `${title} – OwnLedger` : "OwnLedger";
});
