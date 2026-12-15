import { expect, type Page, type Route } from "@playwright/test";

/** Every page of the app, by path and its visible heading. */
export const ROUTES = [
  { path: "/", heading: "Overview" },
  { path: "/inbox", heading: "Inbox" },
  { path: "/documents", heading: "Documents" },
  { path: "/items", heading: "Items" },
  { path: "/warranties", heading: "Warranties" },
  { path: "/search", heading: "Search" },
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

export interface FakeApi {
  /** The calls the page made, as "METHOD /path". */
  calls: string[];
  signedIn: boolean;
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
  const state: FakeApi = { calls: [], signedIn: options.signedIn ?? true };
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
    const body = request.postDataJSON() as Record<string, unknown> | null;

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
