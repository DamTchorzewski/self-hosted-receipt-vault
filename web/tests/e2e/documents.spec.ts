import { expect, test } from "@playwright/test";
import { ADA, mockApi, trackErrors } from "./helpers";

test("documents are listed, filtered by tag and kind, and shown as a list", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/documents");
  const documents = page.getByRole("list", { name: "Documents" });
  await expect(documents.getByRole("link")).toHaveCount(3);
  await expect(page.getByText("3 documents")).toBeVisible();

  await page.getByRole("button", { name: /^garden/ }).click();
  await expect(page).toHaveURL(/tag=garden/);
  await expect(documents.getByRole("link")).toHaveText(["Paragon piła łańcuchowa"]);
  await page.getByRole("button", { name: /^garden/ }).click();

  await page.getByLabel("Kind of document").selectOption("INVOICE");
  await expect(documents.getByRole("link")).toHaveText(["Cordless drill invoice"]);
  await page.getByLabel("Kind of document").selectOption("");

  await page.getByRole("button", { name: "List" }).click();
  await expect(page.getByRole("button", { name: "List" })).toHaveAttribute("aria-pressed", "true");
  await expect(documents.getByRole("link")).toHaveCount(3);
  expectNoErrors();
});

test("a search is kept in the address and finds words without Polish accents", async ({ page }) => {
  await mockApi(page);
  await page.goto("/documents");
  await page.getByLabel("Search documents").fill("pila");
  await expect(page).toHaveURL(/q=pila/);
  await expect(page.getByText("1 document match “pila”")).toBeVisible();
  await expect(page.locator("mark")).toHaveText("Piła łańcuchowa 1 x 649,00");

  await page.getByLabel("Search documents").fill("nothing at all");
  await expect(page.getByRole("heading", { name: "Nothing matches" })).toBeVisible();
  await page.getByRole("button", { name: "Clear the search and filters" }).click();
  await expect(page.getByText("3 documents")).toBeVisible();
});

test("a document's title, kind and tags are edited and saved", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto("/documents");
  await page.getByRole("link", { name: "Cordless drill invoice" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Cordless drill invoice" }),
  ).toBeVisible();
  await expect(page.locator("pre")).toContainText("Harbour Lane Hardware Ltd");
  await expect(page.getByText("From the PDF's own text")).toBeVisible();

  await page.getByLabel("Title").fill("Drill, 18 V");
  await page.getByLabel("Kind").selectOption("WARRANTY");
  await page.getByLabel("Tags").fill("Garage");
  await page.getByLabel("Tags").press("Enter");
  await page.getByRole("button", { name: "Remove the tag tools" }).click();
  await page.getByRole("button", { name: "Save changes" }).click();

  await expect(page.getByText("Changes saved.")).toBeVisible();
  expect(api.patches).toEqual([{ title: "Drill, 18 V", kind: "WARRANTY", tags: ["garage"] }]);
  expectNoErrors();
});

test("deleting a document asks first", async ({ page }) => {
  const api = await mockApi(page);
  await page.goto("/documents/0193f2a0-0000-7000-8000-0000000000d1");
  await page.getByRole("button", { name: "Delete document" }).click();
  const dialog = page.getByRole("alertdialog", { name: "Delete this document?" });
  await dialog.getByRole("button", { name: "Keep it" }).click();
  expect(api.calls.filter((c) => c.startsWith("DELETE"))).toEqual([]);

  await page.getByRole("button", { name: "Delete document" }).click();
  await dialog.getByRole("button", { name: "Delete document" }).click();
  await expect(page).toHaveURL(/\/documents$/);
  await expect(page.getByText("2 documents")).toBeVisible();
});

test("an unknown document says so", async ({ page }) => {
  await mockApi(page);
  await page.goto("/documents/0193f2a0-0000-7000-8000-00000000ffff");
  await expect(page.getByRole("heading", { level: 1, name: "Document not found" })).toBeVisible();
});

test("files dropped in the inbox are uploaded; a file already there links to it", async ({
  page,
}) => {
  // The duplicate answers 409, which the browser logs: no console check here.
  const api = await mockApi(page);
  await page.goto("/inbox");
  await page.getByTestId("upload-input").setInputFiles([
    { name: "receipt.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.7 new") },
    { name: "copy.pdf", mimeType: "application/pdf", buffer: Buffer.from("%PDF-1.7 old") },
  ]);
  const uploads = page.getByRole("list").filter({ hasText: "receipt.pdf" });
  await expect(uploads.getByText("Added, being read")).toBeVisible();
  await expect(uploads.getByText("Already in this space")).toBeVisible();
  expect(api.calls.filter((c) => c.startsWith("POST /api/spaces/"))).toHaveLength(2);

  await page.getByRole("link", { name: "Open copy.pdf" }).click();
  await expect(
    page.getByRole("heading", { level: 1, name: "Paragon piła łańcuchowa" }),
  ).toBeVisible();
});

test("a viewer reads documents but does not add or change them", async ({ page }) => {
  await mockApi(page);
  await page.addInitScript(
    (id) => localStorage.setItem("ownledger.space", id),
    ADA.spaces[1]?.id ?? "",
  );
  await page.goto("/inbox");
  await expect(page.getByRole("heading", { name: "Viewers do not add documents" })).toBeVisible();
  await page.goto("/documents");
  await expect(page.getByRole("link", { name: "Add documents" })).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "No documents yet" })).toBeVisible();
});

test("the search page marks the words it found", async ({ page }) => {
  await mockApi(page);
  await page.goto("/search");
  await expect(page.getByRole("heading", { name: "Type what you remember" })).toBeVisible();
  await page.getByLabel("Search documents").fill("drill");
  await expect(page.getByText("1 document matches “drill”")).toBeVisible();
  await expect(page.getByRole("list", { name: "Results" }).getByRole("link")).toHaveText([
    "Cordless drill invoice",
  ]);
});
