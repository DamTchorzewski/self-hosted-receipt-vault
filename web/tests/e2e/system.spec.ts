import { expect, test } from "@playwright/test";
import { mockApi, onPhone, openAccount, trackErrors } from "./helpers";

test("the administrator sees the parts and reads the server log, filtered", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/");
  if (onPhone()) {
    await openAccount(page);
    await page.getByRole("link", { name: "System and logs" }).click();
  } else {
    await page
      .getByRole("navigation", { name: "Sections" })
      .getByRole("link", { name: "System and logs" })
      .click();
  }
  await expect(page.getByRole("heading", { level: 1, name: "System and logs" })).toBeVisible();
  await expect(page.getByRole("region", { name: "Parts" })).toContainText("v0.1.0");
  await expect(page.getByRole("region", { name: "Parts" })).toContainText("OCR");

  const log = page.getByRole("log", { name: "Server log" });
  await expect(log).toContainText("Started OwnLedgerApplication");
  await expect(log).toContainText("java.io.IOException: Apprise did not answer");
  await page.getByLabel("Show").selectOption("ERROR");
  await expect(log).not.toContainText("Started OwnLedgerApplication");
  await expect(log).toContainText("A reminder was not sent");
  await page.getByLabel("Show").selectOption("INFO");
  await page.getByLabel("Lines with").fill("ocr");
  await expect(log.getByRole("listitem")).toHaveCount(1);
  await expect(log).toContainText("OCR took 41 s");
  expectNoErrors();
});

test("someone who is not the administrator does not see the log", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page, { admin: false });
  await page.goto("/system");
  await expect(page.getByText("Only the administrator reads the log")).toBeVisible();
  await expect(page.getByRole("log")).toHaveCount(0);
  if (!onPhone()) {
    await expect(
      page
        .getByRole("navigation", { name: "Sections" })
        .getByRole("link", { name: "System and logs" }),
    ).toHaveCount(0);
  }
  expectNoErrors();
});
