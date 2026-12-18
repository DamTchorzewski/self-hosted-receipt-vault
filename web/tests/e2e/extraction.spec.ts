import { expect, test } from "@playwright/test";
import { mockApi, trackErrors } from "./helpers";

const RECEIPT = "/documents/0193f2a0-0000-7000-8000-0000000000d1";

test("the details of a receipt are shown with their confidence and confirmed", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto(RECEIPT);

  const details = page.getByRole("list", { name: "The main details" });
  await expect(details.getByText("Sklep Narzędziowy Żuraw")).toBeVisible();
  await expect(details.getByText("2 years")).toBeVisible();
  await expect(page.getByText("To review", { exact: true })).toBeVisible();
  await expect(page.getByText("Read by the rules and the local AI (qwen3-vl:4b)")).toBeVisible();

  const vat = page.getByRole("button", { name: /^Low confidence: The VAT does not fit/ });
  await vat.focus();
  await expect(page.getByRole("tooltip")).toContainText("The VAT does not fit the total");

  const lines = page.getByRole("table");
  await expect(lines.getByRole("row")).toHaveCount(4);
  await expect(lines.getByText("Olej do łańcucha 1L")).toBeVisible();

  await page.getByRole("button", { name: "Confirm details" }).click();
  await expect(page.getByText("Confirmed", { exact: true })).toBeVisible();
  expect(api.confirmations[0]).toMatchObject({
    vendor: "Sklep Narzędziowy Żuraw",
    date: "2026-12-09",
    total: "707.99",
    currency: "PLN",
    warrantyMonths: 24,
    lines: [{ name: "Piła łańcuchowa", quantity: "1", unitPrice: "649.00", amount: "649.00" }, {}],
  });
  await expect(page.getByRole("button", { name: "Confirm details" })).toHaveCount(0);
  expectNoErrors();
});

test("details are corrected by hand, with amounts typed the Polish way", async ({ page }) => {
  const api = await mockApi(page);
  await page.goto(RECEIPT);
  await page.getByRole("button", { name: "Edit details" }).click();

  const form = page.getByRole("form", { name: "Edit the details" });
  await form.getByLabel("Shop", { exact: true }).fill("Żuraw Narzędzia");
  await form.getByLabel("Total", { exact: true }).fill("708,00");
  await form.getByRole("button", { name: "Remove the line Olej do łańcucha 1L" }).click();
  await form.getByRole("button", { name: "Add a line" }).click();
  await form.getByLabel("Name").last().fill("Łańcuch zapasowy");
  await form.getByLabel("Amount").last().fill("59");
  await form.getByRole("button", { name: "Save and confirm" }).click();

  await expect(page.getByText("Confirmed", { exact: true })).toBeVisible();
  expect(api.confirmations[0]).toMatchObject({
    vendor: "Żuraw Narzędzia",
    total: "708.00",
    lines: [{ name: "Piła łańcuchowa" }, { name: "Łańcuch zapasowy", amount: "59.00" }],
  });
  await expect(page.getByRole("list", { name: "The main details" })).toContainText(
    "Żuraw Narzędzia",
  );
});

test("a document still being read waits for its details", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/documents/0193f2a0-0000-7000-8000-0000000000d3");
  await expect(page.getByText("Reading the shop, date and total…")).toBeVisible();
  expectNoErrors();
});

test("the inbox lists what waits for review", async ({ page }) => {
  await mockApi(page);
  await page.goto("/inbox");
  const queue = page.getByRole("region", { name: "To review" });
  await expect(queue.getByRole("link")).toHaveText(["Sklep Narzędziowy Żuraw"]);
  await expect(queue.getByText("1 document")).toBeVisible();
  await queue.getByRole("link").click();
  await expect(page).toHaveURL(/0000000000d1$/);
});

test("the header shows whether OCR and the local AI work", async ({ page }, info) => {
  test.skip(info.project.name === "mobile", "the system status is in the desktop header");
  const api = await mockApi(page);
  api.capabilities[0] = {
    id: "ai",
    label: "Local AI",
    state: "PROBLEM",
    detail: "Ollama answers, but the model qwen3-vl:4b is not pulled.",
  };
  await page.goto("/");
  const status = page.getByTestId("system-status");
  await expect(status).toContainText("Needs attention (Local AI)");
  await status.click();
  await expect(
    page.getByText("Ollama answers, but the model qwen3-vl:4b is not pulled."),
  ).toBeVisible();
  await expect(page.getByText("Photos and scans are read in Polish and English.")).toBeVisible();
});

test("a viewer reads the details but does not confirm them", async ({ page }) => {
  await mockApi(page);
  await page.addInitScript(() =>
    localStorage.setItem("ownledger.space", "0193f2a0-0000-7000-8000-0000000000a2"),
  );
  await page.goto(RECEIPT);
  await expect(page.getByRole("button", { name: "Confirm details" })).toHaveCount(0);
});

test("the scan marks the lines the details were read from", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto(RECEIPT);

  const read = page.getByRole("list", { name: "Lines the details were read from" });
  await expect(read.getByRole("listitem")).toHaveCount(6);
  await expect(read.getByRole("listitem").filter({ hasText: "SUMA PLN 707,99" })).toContainText(
    "Total",
  );
  await expect(read.getByRole("listitem").filter({ hasText: "NIP" })).toContainText("Tax id");
  await expect(read.getByText("Dziękujemy")).toHaveCount(0);
  await expect(page.locator(".scan-line-marked")).toHaveCount(6);
  await expect(page.getByRole("link", { name: /Open the original of/ }).first()).toBeVisible();
  expectNoErrors();
});
