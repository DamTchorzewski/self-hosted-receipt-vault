import { expect, test } from "@playwright/test";
import { mockApi, onPhone, trackErrors } from "./helpers";

const LAPTOP = "/items/0193f2a0-0000-7000-8000-0000000000e1";

test("items are listed with their monthly cost and sorted by a column", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/items");
  const table = page.getByRole("table", { name: /^Items, \d+ in all/ });
  const names = table.getByRole("link");
  await expect(names).toHaveText(["Laptop Corvo 14", "Kosiarka Trawnik 46"]);
  await expect(table.getByRole("row").nth(1)).toContainText("PLN 200.00");

  await table.getByRole("button", { name: "Per month" }).click();
  await expect(names).toHaveText(["Kosiarka Trawnik 46", "Laptop Corvo 14"]);
  await expect(table.getByRole("columnheader", { name: "Per month" })).toHaveAttribute(
    "aria-sort",
    "ascending",
  );

  await page.getByLabel("Search items").fill("kosiarka");
  await expect(names).toHaveText(["Kosiarka Trawnik 46"]);
  await page.getByLabel("Search items").fill("");
  await page.getByLabel("Kind of item").selectOption("ELECTRONICS");
  await expect(names).toHaveText(["Laptop Corvo 14"]);
  expectNoErrors();
});

test("an item shows what it cost, what it is worth and its expenses", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto(LAPTOP);

  if (onPhone()) {
    const phone = page.getByTestId("phone-item");
    const cost = phone.getByRole("region", { name: /Total cost of ownership/ });
    await expect(cost).toContainText("TCO");
    await expect(cost).toContainText("PLN 6,900");
    await expect(
      phone.getByRole("list", { name: "Connected documents" }).getByRole("link", {
        name: /Cordless drill invoice/,
      }),
    ).toBeVisible();
    await expect(phone.getByRole("region", { name: "Depreciation curve" })).toBeVisible();
    await expect(page.getByTestId("phone-header")).toHaveCount(0);
    await expect(page.getByText("Battery")).toBeVisible();
    expectNoErrors();
    return;
  }

  const figures = page.getByRole("region", { name: "Costs in short" });
  await expect(figures).toContainText("Paid in all");
  await expect(figures).toContainText("PLN 6,900");
  await expect(figures).toContainText("PLN 200");
  await expect(page.getByRole("link", { name: "Cordless drill invoice" }).first()).toBeVisible();
  await expect(page.getByRole("figure").first()).toContainText("Paid in all");
  await expect(page.getByText("The same amount each month over 3 years")).toBeVisible();
  await expect(
    page.getByRole("list", { name: "Expenses by kind" }).getByRole("listitem"),
  ).toHaveCount(3);
  await expect(page.getByText("Battery")).toBeVisible();
  expectNoErrors();
});

test("an expense is added, changed and deleted", async ({ page }) => {
  const api = await mockApi(page);
  await page.goto(LAPTOP);

  await page.getByRole("button", { name: "Add an expense" }).click();
  const form = page.getByRole("form", { name: "New expense" });
  await form.getByLabel("What for").fill("Insurance for a year");
  await form.getByLabel("Kind").selectOption("INSURANCE");
  await form.getByLabel("Paid on").fill("2026-11-02");
  await form.getByLabel("Amount in PLN").fill("249,90");
  await form.getByRole("button", { name: "Add the expense" }).click();
  await expect(page.getByText("Insurance for a year")).toBeVisible();
  expect(api.itemRequests.at(-1)?.body).toEqual({
    spentOn: "2026-11-02",
    category: "INSURANCE",
    amount: 249.9,
    description: "Insurance for a year",
  });

  await page.getByRole("button", { name: "Change Battery" }).click();
  await page
    .getByRole("form", { name: "Change the expense" })
    .getByLabel("Amount in PLN")
    .fill("380");
  await page.getByRole("button", { name: "Save the expense" }).click();
  expect(api.itemRequests.at(-1)?.call).toMatch(
    /^PUT .*expenses\/0193f2a0-0000-7000-8000-0000000000f2$/,
  );

  await page.getByRole("button", { name: "Delete Battery" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Delete expense" }).click();
  await expect(page.getByText("Battery")).toHaveCount(0);
});

test("an item is added from a confirmed receipt with its details filled in", async ({ page }) => {
  const api = await mockApi(page);
  await page.goto("/documents/0193f2a0-0000-7000-8000-0000000000d2");
  await page.getByRole("link", { name: "Add as an item" }).click();

  await expect(page.getByRole("heading", { name: "Add an item" })).toBeVisible();
  await expect(page.getByLabel("Price")).toHaveValue("144.00");
  await expect(page.getByLabel("Bought on")).toHaveValue("2026-12-08");
  await page.getByLabel("Name").fill("Cordless drill 18V");
  await page.getByLabel("Kind").selectOption("TOOL");
  await expect(page.getByText(/Loses .* a month for 60 months/)).toBeVisible();
  await page.getByRole("button", { name: "Add the item" }).click();

  await expect(page.getByRole("heading", { level: 1, name: "Cordless drill 18V" })).toBeVisible();
  expect(api.itemRequests[0]?.body).toMatchObject({
    name: "Cordless drill 18V",
    category: "TOOL",
    price: 144,
    currency: "GBP",
    purchasedOn: "2026-12-08",
    documentId: "0193f2a0-0000-7000-8000-0000000000d2",
    depreciation: "STRAIGHT_LINE",
    lifeMonths: 60,
  });
});

test("the overview shows what the items are worth and cost a year", async ({ page }) => {
  await mockApi(page);
  await page.goto("/");
  await expect(page.getByRole("article").filter({ hasText: "Value of your items" })).toContainText(
    "PLN 4,305",
  );
  await expect(
    page.getByRole("article").filter({ hasText: "Yearly cost of owning" }),
  ).toContainText("PLN 2,585");
});

test("a document lists the items it belongs to", async ({ page }) => {
  await mockApi(page);
  await page.goto("/documents/0193f2a0-0000-7000-8000-0000000000d2");
  await page.getByRole("region", { name: "Belongs to" }).getByRole("link").click();
  await expect(page).toHaveURL(/\/items\/0193f2a0-0000-7000-8000-0000000000e1$/);
});

test("an item names its connected documents and where reminders go", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  api.channels.push(
    { id: "c1", name: "Phone", scheme: "tgram", createdAt: "2026-12-01T10:00:00Z" },
    { id: "c2", name: "Team", scheme: "discord", createdAt: "2026-12-01T10:00:00Z" },
  );
  await page.goto(LAPTOP);
  const scope = onPhone() ? page.getByTestId("phone-item") : page.locator("main");
  await expect(
    scope
      .getByRole("list", { name: "Connected documents" })
      .first()
      .getByRole("link", { name: /Receipt.*Cordless drill invoice/ }),
  ).toBeVisible();
  if (onPhone()) {
    await expect(scope.getByTestId("reminder-note")).toHaveText(
      /Reminders go to Telegram and Discord 30, 7 and 1 days before\./,
    );
  }
  expectNoErrors();
});

test("the overview says plainly when reminders have nowhere to go", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/");
  await expect(page.getByTestId("reminder-note").locator("visible=true")).toContainText(
    "Reminders have nowhere to go yet.",
  );
  await expect(
    page
      .getByTestId("reminder-note")
      .locator("visible=true")
      .getByRole("link", { name: "Set up reminders" }),
  ).toHaveAttribute("href", "/settings#reminders");
  expectNoErrors();
});
