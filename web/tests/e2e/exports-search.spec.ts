import { expect, test } from "@playwright/test";
import { HOME, mockApi, onPhone, trackErrors } from "./helpers";

const LAPTOP = "0193f2a0-0000-7000-8000-0000000000e1";

test("an item is exported for a claim or a sale", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto(`/items/${LAPTOP}`);
  if (onPhone()) {
    await page.getByLabel("Actions").click();
    await expect(page.getByRole("link", { name: "Export for a claim" })).toHaveAttribute(
      "href",
      `/api/spaces/${HOME}/exports/items.zip?item=${LAPTOP}&purpose=CLAIM`,
    );
    await expect(page.getByRole("link", { name: "Export for a sale" })).toHaveAttribute(
      "href",
      `/api/spaces/${HOME}/exports/items.zip?item=${LAPTOP}&purpose=SALE`,
    );
    expectNoErrors();
    return;
  }
  await page.getByText("Export", { exact: true }).click();
  const menu = page.getByRole("list", { name: "Export" });
  await expect(menu.getByRole("link", { name: /For a warranty claim/ })).toHaveAttribute(
    "href",
    `/api/spaces/${HOME}/exports/items.zip?item=${LAPTOP}&purpose=CLAIM`,
  );
  await expect(menu.getByRole("link", { name: /Sale summary only/ })).toHaveAttribute(
    "href",
    `/api/spaces/${HOME}/exports/items.pdf?item=${LAPTOP}&purpose=SALE`,
  );
  expectNoErrors();
});

test("chosen items are exported together", async ({ page }) => {
  await mockApi(page);
  await page.goto("/items");
  await expect(page.getByRole("button", { name: "Export chosen" })).toHaveCount(0);
  const boxes = page.getByRole("checkbox", { name: /^Choose / });
  await boxes.nth(0).check();
  await boxes.nth(1).check();
  await expect(page.getByText("2 items chosen")).toBeVisible();
  await page.getByText("Export chosen", { exact: true }).click();
  const href = await page
    .getByRole("list", { name: "Export chosen" })
    .getByRole("link", { name: /For a sale/ })
    .getAttribute("href");
  expect(href).toMatch(/items\.zip\?item=[0-9a-f-]{36}&item=[0-9a-f-]{36}&purpose=SALE$/);
});

test("a document is found by meaning with its time understood", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/search");
  await page.getByRole("button", { name: "Meaning" }).click();
  await expect(page).toHaveURL(/by=meaning/);
  await page.getByLabel("Search documents").fill("the drill I bought last spring");
  const results = page.getByRole("list", { name: "Results" });
  await expect(results.getByRole("link", { name: /Cordless drill invoice/ })).toBeVisible();
  await expect(results).toContainText("82%");
  await expect(page.getByText("spring 2026")).toBeVisible();
  await expect(page.getByText("1 still being prepared")).toBeVisible();
  expectNoErrors();
});

test("search by meaning says when it is off", async ({ page }) => {
  await mockApi(page, { semantic: false });
  await page.goto("/search?by=meaning&q=fridge");
  await expect(page.getByRole("heading", { name: "Search by meaning is off" })).toBeVisible();
});
