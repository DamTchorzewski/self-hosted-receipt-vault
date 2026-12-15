import { expect, test } from "@playwright/test";
import { mockApi, trackErrors } from "./helpers";

test("a channel is added and tested, and reminders are set with quiet hours", async ({ page }) => {
  const expectNoErrors = trackErrors(page);
  const api = await mockApi(page);
  await page.goto("/settings");
  const reminders = page.getByRole("region", { name: "Reminders" });

  const add = reminders.getByRole("form", { name: "Add a channel" });
  await add.getByLabel("Name").fill("Phone");
  await add.getByLabel("Bot token").fill("123456:bot-token");
  await add.getByLabel("Chat id").fill("4242");
  await add.getByRole("button", { name: "Add channel" }).click();
  const channels = reminders.getByRole("list", { name: "Your channels" });
  await expect(channels).toContainText("tgram://…");
  expect(api.channelAdds.at(-1)).toEqual({ name: "Phone", url: "tgram://123456:bot-token/4242" });
  await expect(channels).not.toContainText("bot-token");
  await channels.getByRole("button", { name: "Send a test to Phone" }).click();
  await expect(channels.getByRole("status")).toHaveText("The test message was sent.");

  const when = reminders.getByRole("form", { name: "When to remind you" });
  await when.getByText("14 days").click();
  await when.getByText("1 day", { exact: true }).click();
  await when.getByLabel("Quiet hours: nothing arrives in between").check();
  await when.getByLabel("From").fill("22:30");
  await when.getByRole("button", { name: "Save reminders" }).click();
  await expect(when.getByRole("status")).toHaveText("Saved.");
  expect(api.settingsSaves.at(-1)).toEqual(
    expect.objectContaining({
      daysBefore: [30, 14, 7],
      quietFrom: "22:30",
      quietTo: "07:00",
      zone: "Europe/Warsaw",
    }),
  );

  await expect(reminders.getByRole("list", { name: "Reminders sent lately" })).toContainText(
    "Warranty: Laptop Corvo 14 ends in 30 days",
  );
  expectNoErrors();
});

test("a Discord webhook is refused until it is one", async ({ page }) => {
  const api = await mockApi(page);
  await page.goto("/settings");
  const add = page.getByRole("form", { name: "Add a channel" });
  await add.getByLabel("Name").fill("Family");
  await add.getByLabel("Service").selectOption("discord");
  await add.getByLabel("Webhook URL").fill("https://example.com/hook");
  await add.getByRole("button", { name: "Add channel" }).click();
  await expect(page.getByText("This is not a Discord webhook URL.")).toBeVisible();
  await add.getByLabel("Webhook URL").fill("https://discord.com/api/webhooks/42/abc");
  await add.getByRole("button", { name: "Add channel" }).click();
  await expect(page.getByRole("list", { name: "Your channels" })).toContainText("Family");
  expect(api.channelAdds.at(-1)).toEqual({ name: "Family", url: "discord://42/abc" });
});
