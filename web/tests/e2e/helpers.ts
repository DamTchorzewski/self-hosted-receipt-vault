import { expect, type Page, type Route } from "@playwright/test";

/** Every page of the app, by path and its visible heading. */
export const ROUTES = [
  { path: "/", heading: "Overview" },
  { path: "/inbox", heading: "Inbox" },
  { path: "/documents", heading: "Documents" },
  { path: "/documents/0193f2a0-0000-7000-8000-0000000000d1", heading: "Paragon piła łańcuchowa" },
  { path: "/items", heading: "Items" },
  { path: "/items/0193f2a0-0000-7000-8000-0000000000e1", heading: "Laptop Corvo 14" },
  { path: "/items/new", heading: "Add an item" },
  { path: "/warranties", heading: "Warranties" },
  { path: "/search", heading: "Search" },
  { path: "/search?q=pila", heading: "Search" },
  { path: "/settings", heading: "Settings" },
] as const;

/** The pages someone sees before signing in. */
export const ENTRY_ROUTES = [
  { path: "/sign-in", heading: "Sign in" },
  { path: "/sign-up", heading: "Create an account" },
  { path: `/invite/oli_${"a".repeat(43)}`, heading: "An invitation" },
] as const;

export const ADA = {
  id: "0193f2a0-0000-7000-8000-000000000001",
  email: "ada@example.test",
  displayName: "Ada Lovelace",
  instanceAdmin: true,
  hasPassword: true,
  spaces: [
    { id: "0193f2a0-0000-7000-8000-0000000000a1", name: "Home", currency: "PLN", role: "OWNER" },
    {
      id: "0193f2a0-0000-7000-8000-0000000000a2",
      name: "Workshop",
      currency: "EUR",
      role: "VIEWER",
    },
  ],
};

const HOME = "0193f2a0-0000-7000-8000-0000000000a1";
const DOCUMENTS_PATH = `/api/spaces/${HOME}/documents`;

/** A 1×1 PNG: the fake API's thumbnail. */
const PIXEL = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8/5+hHgAHggJ/PchI7wAAAABJRU5ErkJggg==",
  "base64",
);

/** Documents of Ada's "Home" space: made-up shops and products (DESIGN.md: no real brands). */
export function sampleDocuments() {
  const base = {
    originalName: "",
    contentType: "application/pdf",
    sizeBytes: 38_211,
    sha256: "a".repeat(64),
    pageCount: 1,
    hasThumbnail: true,
    processedAt: "2026-12-10T10:00:05Z",
  };
  return [
    {
      ...base,
      id: "0193f2a0-0000-7000-8000-0000000000d1",
      title: "Paragon piła łańcuchowa",
      kind: "RECEIPT",
      originalName: "paragon-pila.jpg",
      contentType: "image/jpeg",
      status: "READY",
      textSource: "OCR",
      tags: ["garden", "tools"],
      uploadedAt: "2026-12-10T10:00:00Z",
      content: "SKLEP NARZĘDZIOWY ŻURAW\nPiła łańcuchowa 1 x 649,00\nSUMA PLN 707,99",
    },
    {
      ...base,
      id: "0193f2a0-0000-7000-8000-0000000000d2",
      title: "Cordless drill invoice",
      kind: "INVOICE",
      originalName: "invoice-0142.pdf",
      status: "READY",
      textSource: "TEXT_LAYER",
      tags: ["tools"],
      uploadedAt: "2026-12-08T09:00:00Z",
      content: "Harbour Lane Hardware Ltd\nCordless drill 18V 1 x 129.00\nTotal GBP 144.00",
    },
    {
      ...base,
      id: "0193f2a0-0000-7000-8000-0000000000d3",
      title: "Karta gwarancyjna kosiarka",
      kind: "OTHER",
      originalName: "karta.pdf",
      status: "PROCESSING",
      hasThumbnail: false,
      processedAt: undefined,
      tags: [] as string[],
      uploadedAt: "2026-12-11T08:00:00Z",
      content: undefined,
    },
  ];
}

export type SampleDocument = ReturnType<typeof sampleDocuments>[number];

const finding = (
  value: string,
  confidence: "HIGH" | "CHECK" | "LOW",
  source: "RULES" | "AI" | "MEMORY" | "USER",
  reason: string,
) => ({ value, confidence, source, reason });

/** The details read from the sample documents: the Polish receipt waits for review, the invoice is confirmed. */
export function sampleExtractions(): Record<string, Record<string, unknown>> {
  return {
    "0193f2a0-0000-7000-8000-0000000000d1": {
      documentId: "0193f2a0-0000-7000-8000-0000000000d1",
      status: "TO_REVIEW",
      lowest: "LOW",
      method: "RULES_AND_AI",
      model: "qwen3-vl:4b",
      extractedAt: "2026-12-10T10:00:20Z",
      fields: {
        vendor: finding(
          "Sklep Narzędziowy Żuraw",
          "HIGH",
          "RULES",
          "The rules and the local AI read the same.",
        ),
        taxId: finding("5260250995", "HIGH", "RULES", "A Polish tax id with a valid checksum."),
        date: finding("2026-12-09", "CHECK", "AI", "Only the local AI read this; check it."),
        total: finding("707.99", "HIGH", "RULES", "The rules and the local AI read the same."),
        currency: finding("PLN", "HIGH", "RULES", "Printed next to the total."),
        vat: finding("132.39", "LOW", "RULES", "The VAT does not fit the total and the rates."),
        product: finding(
          "Piła łańcuchowa",
          "CHECK",
          "AI",
          "Only the local AI read this; check it.",
        ),
        warrantyMonths: finding("24", "HIGH", "RULES", "Printed as 24 miesiące gwarancji."),
        lines: {
          items: [
            { name: "Piła łańcuchowa", quantity: "1", unitPrice: "649.00", amount: "649.00" },
            { name: "Olej do łańcucha 1L", quantity: "2", unitPrice: "29.50", amount: "59.00" },
          ],
          confidence: "CHECK",
          source: "RULES",
          reason: "The lines add up to 708.00, not the total 707.99.",
        },
      },
    },
    "0193f2a0-0000-7000-8000-0000000000d2": {
      documentId: "0193f2a0-0000-7000-8000-0000000000d2",
      status: "CONFIRMED",
      lowest: "HIGH",
      method: "RULES",
      extractedAt: "2026-12-08T09:00:20Z",
      confirmedAt: "2026-12-08T09:10:00Z",
      fields: {
        vendor: finding("Harbour Lane Hardware Ltd", "HIGH", "USER", "Confirmed by you."),
        date: finding("2026-12-08", "HIGH", "USER", "Confirmed by you."),
        total: finding("144.00", "HIGH", "USER", "Confirmed by you."),
        currency: finding("GBP", "HIGH", "USER", "Confirmed by you."),
        lines: { items: [], confidence: "LOW", source: "RULES", reason: "No lines were found." },
      },
    },
  };
}

const LAPTOP = "0193f2a0-0000-7000-8000-0000000000e1";
const MOWER = "0193f2a0-0000-7000-8000-0000000000e2";

function curve(price: number, months: number, residual: number) {
  return Array.from({ length: months + 1 }, (_, m) => {
    const on = new Date(Date.UTC(2025, 5 + m, 15)).toISOString().slice(0, 10);
    return { on, value: Math.round((price - ((price - residual) * m) / months) * 100) / 100 };
  });
}

/** Items of Ada's "Home" space, the laptop with its purchase receipt and expenses (made-up products). */
export function sampleItems(): Record<string, Record<string, unknown>> {
  const laptop = {
    id: LAPTOP,
    name: "Laptop Corvo 14",
    category: "ELECTRONICS",
    purchasedOn: "2025-06-15",
    price: 6000,
    currency: "PLN",
    document: { id: "0193f2a0-0000-7000-8000-0000000000d2", title: "Cordless drill invoice" },
    serialNumber: "CV14-2025-0042",
    depreciation: "STRAIGHT_LINE",
    lifeMonths: 36,
    residual: 600,
    costs: {
      purchase: 6000,
      upgrades: 400,
      care: 500,
      paid: 6900,
      value: 3300,
      costOfOwning: 3600,
      months: 18,
      perMonth: 200,
      perYear: 2400,
      byCategory: [
        { category: "UPGRADE", amount: 400 },
        { category: "PARTS", amount: 350 },
        { category: "SERVICE", amount: 150 },
        { category: "INSURANCE", amount: 0 },
        { category: "ENERGY", amount: 0 },
        { category: "OTHER", amount: 0 },
      ],
      curve: curve(6000, 36, 600),
      lastYear: Array.from({ length: 12 }, (_, i) => ({
        month: `2026-${String(i + 1).padStart(2, "0")}`,
        spent: i === 1 ? 350 : i === 2 ? 150 : 0,
      })),
    },
    expenses: [
      {
        id: "0193f2a0-0000-7000-8000-0000000000f3",
        spentOn: "2026-03-01",
        category: "SERVICE",
        amount: 150,
        description: "Cleaning and new paste",
      },
      {
        id: "0193f2a0-0000-7000-8000-0000000000f2",
        spentOn: "2026-02-10",
        category: "PARTS",
        amount: 350,
        description: "Battery",
      },
      {
        id: "0193f2a0-0000-7000-8000-0000000000f1",
        spentOn: "2025-08-02",
        category: "UPGRADE",
        amount: 400,
        description: "32 GB of memory",
      },
    ],
  };
  const mower = {
    id: MOWER,
    name: "Kosiarka Trawnik 46",
    category: "TOOL",
    purchasedOn: "2024-04-20",
    price: 1499,
    currency: "PLN",
    depreciation: "STRAIGHT_LINE",
    lifeMonths: 60,
    residual: 150,
    costs: {
      purchase: 1499,
      upgrades: 0,
      care: 0,
      paid: 1499,
      value: 1004.5,
      costOfOwning: 494.5,
      months: 32,
      perMonth: 15.45,
      perYear: 185.4,
      byCategory: [],
      curve: curve(1499, 60, 150),
      lastYear: Array.from({ length: 12 }, (_, i) => ({ month: `2026-${i + 1}`, spent: 0 })),
    },
    expenses: [],
  };
  return { [LAPTOP]: laptop, [MOWER]: mower };
}

function summary(item: Record<string, unknown>) {
  const costs = item.costs as Record<string, unknown> & { lastYear: { spent: number }[] };
  return {
    id: item.id,
    name: item.name,
    category: item.category,
    purchasedOn: item.purchasedOn,
    price: item.price,
    currency: item.currency,
    paid: costs.paid,
    value: costs.value,
    perMonth: costs.perMonth,
    perYear: costs.perYear,
    disposedOn: item.disposedOn,
    lastYear: costs.lastYear.map((m) => m.spent),
  };
}

export interface FakeApi {
  /** The calls the page made, as "METHOD /path". */
  calls: string[];
  signedIn: boolean;
  documents: SampleDocument[];
  /** The bodies of PATCH requests to documents. */
  patches: unknown[];
  /** The details read from documents, by document id. */
  extractions: Record<string, Record<string, unknown>>;
  /** The bodies of PUT requests to extractions. */
  confirmations: unknown[];
  /** Items by id, as the item page gets them. */
  items: Record<string, Record<string, unknown>>;
  /** The bodies of item and expense requests, as "METHOD path" and body. */
  itemRequests: { call: string; body: unknown }[];
  /** The answer for the header's status chips. */
  capabilities: { id: string; label: string; state: "ON" | "OFF" | "PROBLEM"; detail: string }[];
}

interface Options {
  signedIn?: boolean;
  signup?: "FIRST_ACCOUNT" | "OPEN" | "INVITE";
  oidc?: boolean;
}

/**
 * A small fake of the API: signed in as Ada (or not), sign-in with the password "correct horse battery".
 * A request it does not know answers 501 and fails the page's error check.
 */
export async function mockApi(page: Page, options: Options = {}): Promise<FakeApi> {
  const state: FakeApi = {
    calls: [],
    signedIn: options.signedIn ?? true,
    documents: sampleDocuments(),
    patches: [],
    extractions: sampleExtractions(),
    confirmations: [],
    items: sampleItems(),
    itemRequests: [],
    capabilities: [
      {
        id: "ai",
        label: "Local AI",
        state: "ON",
        detail: "qwen3-vl:4b reads the details of documents on this server.",
      },
      {
        id: "ocr",
        label: "OCR",
        state: "ON",
        detail: "Photos and scans are read in Polish and English.",
      },
    ],
  };
  const problem = (route: Route, status: number, code: string, detail: string) =>
    route.fulfill({
      status,
      contentType: "application/problem+json",
      json: { status, code, detail, title: detail },
    });

  await page.route("**/api/**", async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    const call = `${request.method()} ${url.pathname}`;
    state.calls.push(call);
    const multipart = request.headers()["content-type"]?.startsWith("multipart/") ?? false;
    const body = multipart ? null : (request.postDataJSON() as Record<string, unknown> | null);

    if (url.pathname.startsWith(`/api/spaces/${ADA.spaces[1]?.id}/documents`)) {
      return route.fulfill({
        json: url.pathname.endsWith("/tags") ? [] : { items: [], total: 0 },
      });
    }
    if (url.pathname.startsWith(`/api/spaces/${ADA.spaces[1]?.id}/items`)) {
      return route.fulfill({
        json: url.pathname.endsWith("/totals")
          ? { currency: "EUR", items: 0, value: 0, perYear: 0, inOtherCurrencies: 0 }
          : { items: [], total: 0 },
      });
    }
    if (url.pathname.startsWith(`/api/spaces/${HOME}/items`)) {
      return items(route, request.method(), url, body);
    }
    if (url.pathname === `/api/spaces/${HOME}/extractions/to-review`) {
      const items = state.documents
        .filter((d) => state.extractions[d.id]?.status === "TO_REVIEW")
        .map((d) => {
          const e = state.extractions[d.id] as {
            fields: Record<string, { value: string } | undefined>;
          } & Record<string, unknown>;
          return {
            documentId: d.id,
            title: d.title,
            vendor: e.fields.vendor?.value,
            date: e.fields.date?.value,
            total: e.fields.total ? Number(e.fields.total.value) : undefined,
            currency: e.fields.currency?.value,
            lowest: e.lowest,
            extractedAt: e.extractedAt,
          };
        });
      return route.fulfill({ json: { items, total: items.length } });
    }
    if (url.pathname.startsWith(`/api/spaces/${ADA.spaces[1]?.id}/extractions`)) {
      return route.fulfill({ json: { items: [], total: 0 } });
    }
    if (url.pathname.startsWith(DOCUMENTS_PATH) && url.pathname.includes("/extraction")) {
      return extraction(route, request.method(), url, body);
    }
    if (url.pathname.startsWith(DOCUMENTS_PATH)) {
      return documents(route, request.method(), url, body, multipart);
    }

    switch (call) {
      case "GET /api/system/info":
        return route.fulfill({
          json: { name: "OwnLedger", version: "0.1.0", capabilities: state.capabilities },
        });
      case "GET /api/auth/options":
        return route.fulfill({
          json: {
            signup: options.signup ?? "INVITE",
            oidc: options.oidc
              ? { label: "Authentik", url: "/oauth2/authorization/oidc" }
              : undefined,
          },
        });
      case "GET /api/me":
        return state.signedIn
          ? route.fulfill({ json: ADA })
          : problem(route, 401, "unauthenticated", "Sign in first.");
      case "POST /api/auth/login":
        if (body?.password !== "correct horse battery") {
          return problem(route, 401, "bad-credentials", "The e-mail or the password is not right.");
        }
        state.signedIn = true;
        return route.fulfill({ json: ADA });
      case "POST /api/auth/signup":
        state.signedIn = true;
        return route.fulfill({ status: 201, json: { ...ADA, displayName: body?.displayName } });
      case "POST /api/auth/logout":
        state.signedIn = false;
        return route.fulfill({ status: 204 });
      case "GET /api/me/tokens":
        return route.fulfill({ json: [] });
      case "POST /api/me/tokens":
        return route.fulfill({
          status: 201,
          json: {
            token: {
              id: "t1",
              name: body?.name,
              prefix: "olt_abcdef",
              createdAt: "2026-12-14T10:00:00Z",
            },
            secret: `olt_${"x".repeat(43)}`,
          },
        });
      case `GET /api/spaces/${ADA.spaces[0]?.id}/members`:
        return route.fulfill({
          json: [
            {
              userId: ADA.id,
              email: ADA.email,
              displayName: ADA.displayName,
              role: "OWNER",
              joinedAt: "2026-12-01T10:00:00Z",
            },
            {
              userId: "0193f2a0-0000-7000-8000-000000000002",
              email: "charles@example.test",
              displayName: "Charles Babbage",
              role: "EDITOR",
              joinedAt: "2026-12-02T10:00:00Z",
            },
          ],
        });
      case `GET /api/spaces/${ADA.spaces[0]?.id}/invitations`:
        return route.fulfill({ json: [] });
      case `POST /api/spaces/${ADA.spaces[0]?.id}/invitations`:
        return route.fulfill({
          status: 201,
          json: {
            invitation: {
              id: "i1",
              role: body?.role,
              createdAt: "2026-12-14T10:00:00Z",
              expiresAt: "2026-12-21T10:00:00Z",
            },
            token: `oli_${"b".repeat(43)}`,
          },
        });
    }
    if (request.method() === "GET" && url.pathname.startsWith("/api/invitations/oli_")) {
      return route.fulfill({
        json: {
          spaceName: "Home",
          role: "EDITOR",
          invitedBy: "Ada Lovelace",
          expiresAt: "2026-12-21T10:00:00Z",
        },
      });
    }
    return route.fulfill({ status: 501, json: { title: `not mocked: ${call}` } });
  });

  function documents(
    route: Route,
    method: string,
    url: URL,
    body: Record<string, unknown> | null,
    multipart: boolean,
  ) {
    const rest = url.pathname.slice(DOCUMENTS_PATH.length);
    if (rest === "" && method === "GET") {
      const q = url.searchParams.get("q")?.toLowerCase();
      const tag = url.searchParams.get("tag");
      const kind = url.searchParams.get("kind");
      const plain = (text: string) =>
        text
          .normalize("NFD")
          .replace(/\p{Diacritic}/gu, "")
          .replace(/ł/g, "l")
          .toLowerCase();
      const items = state.documents
        .filter((d) => !tag || d.tags.includes(tag))
        .filter((d) => !kind || d.kind === kind)
        .filter((d) => !q || plain(`${d.title} ${d.content ?? ""}`).includes(plain(q)))
        .map(({ content, ...summary }) => ({
          ...summary,
          snippet: q && content ? `\uE000${content.split("\n")[1] ?? ""}\uE001` : undefined,
        }));
      return route.fulfill({ json: { items, total: items.length } });
    }
    if (rest === "" && method === "POST" && multipart) {
      const text = route.request().postData() ?? "";
      if (text.includes("copy")) {
        return route.fulfill({
          status: 409,
          contentType: "application/problem+json",
          json: {
            status: 409,
            code: "document-exists",
            detail: "This file is in the space already.",
            documentId: state.documents[0]?.id,
          },
        });
      }
      const created = { ...sampleDocuments()[2], id: "0193f2a0-0000-7000-8000-0000000000d9" };
      state.documents.unshift(created);
      return route.fulfill({ status: 201, json: created });
    }
    if (rest === "/tags") {
      const counts = new Map<string, number>();
      for (const d of state.documents)
        for (const t of d.tags) counts.set(t, (counts.get(t) ?? 0) + 1);
      return route.fulfill({
        json: [...counts]
          .map(([name, count]) => ({ name, count }))
          .sort((a, b) => b.count - a.count),
      });
    }
    const [, id, part] = rest.split("/");
    const document = state.documents.find((d) => d.id === id);
    if (!document) {
      return route.fulfill({
        status: 404,
        contentType: "application/problem+json",
        json: { status: 404, code: "document-not-found", detail: "There is no such document." },
      });
    }
    if (part === "thumbnail") return route.fulfill({ contentType: "image/png", body: PIXEL });
    if (part === "file") return route.fulfill({ contentType: "application/pdf", body: "%PDF-1.7" });
    if (part === "read") return route.fulfill({ json: { ...document, status: "PROCESSING" } });
    if (method === "PATCH") {
      state.patches.push(body);
      Object.assign(document, body);
      return route.fulfill({ json: document });
    }
    if (method === "DELETE") {
      state.documents = state.documents.filter((d) => d !== document);
      return route.fulfill({ status: 204 });
    }
    return route.fulfill({ json: document });
  }

  function items(route: Route, method: string, url: URL, body: Record<string, unknown> | null) {
    const rest = url.pathname.slice(`/api/spaces/${HOME}/items`.length);
    const [, id, part, expenseId] = rest.split("/");
    if (rest === "/totals") {
      const owned = Object.values(state.items).map(summary);
      return route.fulfill({
        json: {
          currency: "PLN",
          items: owned.length,
          value: owned.reduce((sum, i) => sum + Number(i.value), 0),
          perYear: owned.reduce((sum, i) => sum + Number(i.perYear), 0),
          inOtherCurrencies: 0,
        },
      });
    }
    if (rest === "" && method === "GET") {
      const q = url.searchParams.get("q")?.toLowerCase();
      const category = url.searchParams.get("category");
      const document = url.searchParams.get("document");
      const list = Object.values(state.items)
        .filter((i) => !q || String(i.name).toLowerCase().includes(q))
        .filter((i) => !category || i.category === category)
        .filter((i) => !document || (i.document as { id?: string } | undefined)?.id === document)
        .map(summary);
      return route.fulfill({ json: { items: list, total: list.length } });
    }
    if (method !== "GET") state.itemRequests.push({ call: `${method} ${rest}`, body });
    if (rest === "" && method === "POST") {
      const created = {
        ...body,
        id: "0193f2a0-0000-7000-8000-0000000000e9",
        currency: body?.currency ?? "PLN",
        residual: body?.residual ?? 0,
        costs: {
          ...(sampleItems()[MOWER]?.costs as object),
          purchase: body?.price,
          paid: body?.price,
          value: body?.price,
          costOfOwning: 0,
          perMonth: 0,
          perYear: 0,
          months: 0,
        },
        expenses: [],
      };
      state.items[created.id] = created;
      return route.fulfill({ status: 201, json: created });
    }
    const item = id ? state.items[id] : undefined;
    if (!item) {
      return route.fulfill({
        status: 404,
        contentType: "application/problem+json",
        json: {
          status: 404,
          code: "item-not-found",
          detail: "There is no such item in this space.",
        },
      });
    }
    if (part === "expenses") {
      const expenses = item.expenses as Record<string, unknown>[];
      if (method === "POST") {
        expenses.unshift({
          ...body,
          id: `0193f2a0-0000-7000-8000-00000000${String(expenses.length).padStart(4, "0")}`,
        });
        return route.fulfill({ status: 201, json: item });
      }
      if (method === "DELETE") {
        item.expenses = expenses.filter((e) => e.id !== expenseId);
        return route.fulfill({ json: item });
      }
      if (method === "PUT") {
        Object.assign(expenses.find((e) => e.id === expenseId) ?? {}, body);
        return route.fulfill({ json: item });
      }
    }
    if (method === "DELETE") {
      if (id) delete state.items[id];
      return route.fulfill({ status: 204 });
    }
    if (method === "PUT") {
      Object.assign(item, body);
      return route.fulfill({ json: item });
    }
    return route.fulfill({ json: item });
  }

  function extraction(
    route: Route,
    method: string,
    url: URL,
    body: Record<string, unknown> | null,
  ) {
    const [, id, , action] = url.pathname.slice(DOCUMENTS_PATH.length).split("/");
    const current = id ? state.extractions[id] : undefined;
    if (action === "read") {
      if (current) current.extractedAt = new Date().toISOString();
      return route.fulfill({ status: 202, body: "" });
    }
    if (method === "PUT" && id) {
      state.confirmations.push(body);
      const user = (value: unknown) =>
        typeof value === "string" || typeof value === "number"
          ? finding(String(value), "HIGH", "USER", "Typed by you.")
          : undefined;
      const b = body ?? {};
      const confirmed = {
        documentId: id,
        status: "CONFIRMED",
        lowest: "HIGH",
        method: current?.method ?? "RULES",
        model: current?.model,
        extractedAt: current?.extractedAt ?? "2026-12-10T10:00:20Z",
        confirmedAt: "2026-12-15T12:00:00Z",
        fields: {
          vendor: user(b.vendor),
          taxId: user(b.taxId),
          number: user(b.number),
          date: user(b.date),
          total: user(b.total),
          currency: user(b.currency),
          vat: user(b.vat),
          warrantyMonths: user(b.warrantyMonths),
          product: user(b.product),
          serialNumber: user(b.serialNumber),
          lines: {
            items: (b.lines as unknown[] | undefined) ?? [],
            confidence: "HIGH",
            source: "USER",
            reason: "Confirmed by you.",
          },
        },
      };
      state.extractions[id] = confirmed;
      return route.fulfill({ json: confirmed });
    }
    if (!current) {
      return route.fulfill({
        status: 404,
        contentType: "application/problem+json",
        json: {
          status: 404,
          code: "extraction-not-found",
          detail: "The details are not read yet.",
        },
      });
    }
    return route.fulfill({ json: current });
  }

  return state;
}

/** Collects console errors and uncaught exceptions (a CSP violation is one); assert with `expectNoErrors`. */
export function trackErrors(page: Page): () => void {
  const errors: string[] = [];
  page.on("console", (message) => {
    // A 401 from /api/me is how a signed-out visitor is recognised; the browser logs it as a failed load.
    if (message.type() !== "error" || message.text().includes("401")) return;
    // So is a 404 for the details of a document that is still being read.
    if (message.text().includes("404") && message.location().url.includes("/extraction")) return;
    errors.push(message.text());
  });
  page.on("pageerror", (error) => errors.push(error.message));
  return () => expect(errors, "console errors").toEqual([]);
}

export async function expectNoHorizontalScroll(page: Page): Promise<void> {
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(overflow).toBeLessThanOrEqual(0);
}
