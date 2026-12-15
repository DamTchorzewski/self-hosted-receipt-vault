import { expect, type Page, type Route } from "@playwright/test";

/** Every page of the app, by path and its visible heading. */
export const ROUTES = [
  { path: "/", heading: "Overview" },
  { path: "/inbox", heading: "Inbox" },
  { path: "/documents", heading: "Documents" },
  { path: "/documents/0193f2a0-0000-7000-8000-0000000000d1", heading: "Paragon piła łańcuchowa" },
  { path: "/items", heading: "Items" },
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

export interface FakeApi {
  /** The calls the page made, as "METHOD /path". */
  calls: string[];
  signedIn: boolean;
  documents: SampleDocument[];
  /** The bodies of PATCH requests to documents. */
  patches: unknown[];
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
    if (url.pathname.startsWith(DOCUMENTS_PATH)) {
      return documents(route, request.method(), url, body, multipart);
    }

    switch (call) {
      case "GET /api/system/info":
        return route.fulfill({ json: { name: "OwnLedger", version: "0.1.0" } });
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

  return state;
}

/** Collects console errors and uncaught exceptions (a CSP violation is one); assert with `expectNoErrors`. */
export function trackErrors(page: Page): () => void {
  const errors: string[] = [];
  page.on("console", (message) => {
    // A 401 from /api/me is how a signed-out visitor is recognised; the browser logs it as a failed load.
    if (message.type() === "error" && !message.text().includes("401")) errors.push(message.text());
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
