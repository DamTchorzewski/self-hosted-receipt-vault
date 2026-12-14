import { expect, test } from "@playwright/test";
import { ROUTES, expectNoHorizontalScroll, mockApi, trackErrors } from "./helpers";

for (const route of ROUTES) {
  test(`${route.path} shows its page without errors`, async ({ page }) => {
    const expectNoErrors = trackErrors(page);
    await mockApi(page);
    const response = await page.goto(route.path);
    expect(response?.status()).toBe(200);
    await expect(page.getByRole("heading", { level: 1, name: route.heading })).toBeVisible();
    await expectNoHorizontalScroll(page);
    expectNoErrors();
  });
}

test("an unknown address shows the not-found page", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/no/such/page");
  await expect(page.getByRole("heading", { name: "No page at this address" })).toBeVisible();
  await page.getByRole("link", { name: "Go to the inbox" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Inbox" })).toBeVisible();
  expectNoErrors();
});

test("the theme switch is remembered", async ({ page }) => {
  await mockApi(page);
  await page.emulateMedia({ colorScheme: "light" });
  await page.goto("/");
  await page.getByRole("button", { name: "Use the dark theme" }).first().click();
  await expect(page.locator("html")).toHaveClass(/dark/);
  await page.reload();
  await expect(page.locator("html")).toHaveClass(/dark/);
});
