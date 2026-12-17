import { expect, test } from "@playwright/test";
import { ROUTES, expectNoHorizontalScroll, mockApi, openAccount, trackErrors } from "./helpers";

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
  await page.getByRole("link", { name: "Go to the overview" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Overview" })).toBeVisible();
  expectNoErrors();
});

test("the theme switch is remembered", async ({ page }) => {
  await mockApi(page);
  await page.emulateMedia({ colorScheme: "light" });
  await page.goto("/");
  await openAccount(page);
  await page.getByRole("button", { name: "Use the dark theme" }).locator("visible=true").click();
  await expect(page.locator("html")).toHaveClass(/dark/);
  await page.reload();
  await expect(page.locator("html")).toHaveClass(/dark/);
});

test("the command palette jumps to a section", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/");
  await expect(page.getByRole("heading", { level: 1, name: "Overview" })).toBeVisible();
  await page.keyboard.press("Control+k");
  await page.getByRole("combobox", { name: "Command" }).fill("warr");
  await page.keyboard.press("Enter");
  await expect(page.getByRole("heading", { level: 1, name: "Warranties" })).toBeVisible();
  expectNoErrors();
});
