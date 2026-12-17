import { expect, test } from "@playwright/test";
import { mockApi, onPhone, trackErrors } from "./helpers";

test("the countdown groups dates by where they stand and the overview counts them", async ({
  page,
}) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/warranties");
  const ending = page.getByRole("region", { name: /Ending soon/ });
  await expect(ending).toContainText("Laptop Corvo 14");
  await expect(ending).toContainText("ends in 12 days");
  await expect(ending.getByRole("progressbar")).toHaveAttribute("aria-valuenow", /^\d+$/);
  await expect(page.getByRole("region", { name: /Ended/ })).toContainText("ended 35 days ago");

  await page.goto("/");
  const figures = page.getByRole("region", { name: "Figures" });
  await expect(figures).toContainText("Active warranties2");
  await expect(figures).toContainText("Ending within 30 days1");
  await expect(
    page.getByRole("region", { name: onPhone() ? "Warranty countdown" : "Ending next" }),
  ).toContainText("Lawn mower service");
  expectNoErrors();
});

test("a warranty is added with its end suggested from its kind", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto("/warranties");
  await page.getByRole("button", { name: "Add a date" }).first().click();
  const form = page.getByRole("form", { name: "Add a warranty or date" });
  await form.getByLabel("Kind").selectOption("INSPECTION");
  await expect(form.getByLabel("Comes back every (months)")).toHaveValue("12");
  await form.getByLabel("Name").fill("Car inspection");
  await form.getByLabel("From").fill("2026-12-01");
  await expect(form.getByLabel("Until")).toHaveValue("2027-12-01");
  await form.getByLabel("Who covers it").fill("Station 7");
  await form.getByRole("button", { name: "Add the date" }).click();

  await expect(form).toBeHidden();
  await expect(page.getByText("Car inspection")).toBeVisible();
  expect(api.coverageRequests.at(-1)).toEqual({
    call: "POST ",
    body: expect.objectContaining({
      kind: "INSPECTION",
      title: "Car inspection",
      startsOn: "2026-12-01",
      endsOn: "2027-12-01",
      repeatMonths: 12,
      provider: "Station 7",
    }),
  });
  expectNoErrors();
});

test("an inspection marked done moves to its next period and a date is deleted", async ({
  page,
}) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto("/warranties");
  await page.getByRole("button", { name: "Done" }).click();
  // Done before its date: the next period starts where this one ends, so it starts later.
  await expect(page.getByRole("region", { name: /Starts later/ })).toContainText(
    "Lawn mower service",
  );
  expect(api.coverageRequests.at(-1)?.call).toMatch(/^POST \/.+\/done$/);

  await page.getByRole("button", { name: "Delete Home contents insurance" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Delete" }).click();
  await expect(page.getByText("Home contents insurance")).toBeHidden();
  expectNoErrors();
});

test("the calendar marks the day a warranty ends and lists it", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/warranties?view=calendar");
  const end = new Date();
  end.setDate(end.getDate() + 12);
  if (end.getMonth() !== new Date().getMonth()) {
    await page.getByRole("button", { name: "Next month" }).click();
  }
  const day = page.getByRole("button", { name: /: 1 ending or due$/ }).first();
  await day.click();
  await expect(day).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByRole("region", { name: new RegExp(String(end.getDate())) })).toContainText(
    "Laptop Corvo 14",
  );
  expectNoErrors();
});

test("an item lists its warranties", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  await mockApi(page);
  await page.goto("/items/0193f2a0-0000-7000-8000-0000000000e1");
  const section = page.getByRole("region", { name: "Warranties and dates" });
  await expect(section).toContainText("Laptop Corvo 14");
  await expect(section).toContainText("ends in 12 days");
  expectNoErrors();
});
