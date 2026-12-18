import { expect, test } from "@playwright/test";
import { mockApi, onPhone, openAccount, trackErrors } from "./helpers";

test("an owner sees the members and creates an invitation link", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto("/settings");
  await expect(page.getByText("Charles Babbage", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Create a link" }).click();
  await expect(page.getByLabel("Invitation link")).toHaveValue(/\/invite\/oli_b+$/);
  expect(api.calls).toContain(`POST /api/spaces/0193f2a0-0000-7000-8000-0000000000a1/invitations`);
  expectNoErrors();
});

test("a new API token is shown once", async ({ page }) => {
  await mockApi(page);
  await page.goto("/settings");
  await page.getByLabel("Token name").fill("backup script");
  await page.getByRole("button", { name: "Create a token" }).click();
  await expect(page.getByText("Copy the token now: it is not shown again.")).toBeVisible();
  await expect(page.getByText(/^olt_x+$/)).toBeVisible();
});

test("the space switch is remembered", async ({ page }) => {
  await mockApi(page);
  await page.goto("/settings");
  await openAccount(page);
  if (onPhone()) {
    await page
      .getByRole("combobox", { name: "Space", exact: true })
      .locator("visible=true")
      .selectOption({ label: "Workshop" });
  } else {
    await page.getByRole("menuitemradio", { name: "Workshop" }).click();
  }
  await expect(page.getByText("You are its viewer.")).toBeVisible();
  await page.reload();
  await expect(page.getByText("You are its viewer.")).toBeVisible();
});
