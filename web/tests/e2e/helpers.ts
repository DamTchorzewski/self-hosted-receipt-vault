import { expect, type Page } from "@playwright/test";

/** Every page of the app, by path and its visible heading. */
export const ROUTES = [
  { path: "/", heading: "Inbox" },
  { path: "/documents", heading: "Documents" },
  { path: "/items", heading: "Items" },
  { path: "/warranties", heading: "Warranties" },
  { path: "/search", heading: "Search" },
  { path: "/settings", heading: "Settings" },
] as const;

/** Answers the API with fixtures; a request the test did not expect fails it. */
export async function mockApi(page: Page): Promise<void> {
  await page.route("**/api/**", async (route) => {
    const url = new URL(route.request().url());
    if (url.pathname === "/api/system/info") {
      return route.fulfill({ json: { name: "OwnLedger", version: "0.1.0" } });
    }
    return route.fulfill({ status: 501, json: { title: `not mocked: ${url.pathname}` } });
  });
}

/** Collects console errors and uncaught exceptions (a CSP violation is one); assert with `expectNoErrors`. */
export function trackErrors(page: Page): () => void {
  const errors: string[] = [];
  page.on("console", (message) => {
    if (message.type() === "error") errors.push(message.text());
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
