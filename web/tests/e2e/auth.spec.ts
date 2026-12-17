import { expect, test } from "@playwright/test";
import { expectNoHorizontalScroll, mockApi, openAccount, trackErrors } from "./helpers";

test("a signed-out visitor is sent to sign in and comes back afterwards", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page, { signedIn: false });
  await page.goto("/items");
  await expect(page).toHaveURL(/\/sign-in\?next=(%2F|\/)items$/);
  await expect(page.getByRole("heading", { level: 1, name: "Sign in" })).toBeVisible();
  await expectNoHorizontalScroll(page);

  await page.getByLabel("E-mail").fill("ada@example.test");
  await page.getByLabel("Password").fill("not the password");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("alert")).toHaveText("The e-mail or the password is not right.");

  await page.getByLabel("Password").fill("correct horse battery");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Items" })).toBeVisible();
  expectNoErrors();
});

test("signing out returns to the sign-in page", async ({ page }) => {
  await mockApi(page);
  await page.goto("/");
  await openAccount(page);
  await page.getByRole("button", { name: "Sign out" }).locator("visible=true").click();
  await expect(page.getByRole("heading", { level: 1, name: "Sign in" })).toBeVisible();
});

test("a closed instance explains that sign-up needs an invitation", async ({ page }) => {
  await mockApi(page, { signedIn: false, signup: "INVITE" });
  await page.goto("/sign-up");
  await expect(
    page.getByText("New accounts on this instance need an invitation link."),
  ).toBeVisible();
  await expect(page.getByRole("textbox")).toHaveCount(0);
});

test("the first account is created from the sign-in page", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page, { signedIn: false, signup: "FIRST_ACCOUNT" });
  await page.goto("/sign-in");
  await page.getByRole("link", { name: "Create the first account" }).click();
  await expect(page.getByText("The first account administers this instance")).toBeVisible();
  await page.getByLabel("Your name").fill("Ada Lovelace");
  await page.getByLabel("E-mail").fill("ada@example.test");
  await page.getByLabel("Password").fill("short");
  await page.getByRole("button", { name: "Create the account" }).click();
  await expect(page.getByRole("alert")).toContainText("at least 10 characters");
  await page.getByLabel("Password").fill("correct horse battery");
  await page.getByRole("button", { name: "Create the account" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Overview" })).toBeVisible();
  expectNoErrors();
});

test("single sign-on is offered when the instance has it", async ({ page }) => {
  await mockApi(page, { signedIn: false, oidc: true });
  await page.goto("/sign-in");
  await expect(page.getByRole("link", { name: "Authentik" })).toHaveAttribute(
    "href",
    "/oauth2/authorization/oidc",
  );
});

test("an invitation link explains itself and leads to an account", async ({ page }) => {
  await mockApi(page, { signedIn: false });
  await page.goto(`/invite/oli_${"a".repeat(43)}`);
  await expect(page.getByText("Ada Lovelace invited you to the space “Home”.")).toBeVisible();
  await page.getByRole("link", { name: "Create an account" }).click();
  await expect(page.getByText("invited you to “Home” as editor")).toBeVisible();
});
