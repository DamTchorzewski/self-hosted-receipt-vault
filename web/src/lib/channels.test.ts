import { describe, expect, it } from "vitest";
import { channelName, channelUrl, reminderSummary } from "./channels";

describe("channelUrl", () => {
  it("builds a Telegram URL from a bot token and a chat id", () => {
    expect(channelUrl("telegram", { token: "123456:ABC-xyz_9", chat: "-1001234" })).toEqual({
      url: "tgram://123456:ABC-xyz_9/-1001234",
    });
    expect(channelUrl("telegram", { token: "nope", chat: "1" })).toHaveProperty("error");
  });

  it("turns a Discord webhook into a discord:// URL", () => {
    expect(
      channelUrl("discord", { webhook: "https://discord.com/api/webhooks/42/abc-DEF_1" }),
    ).toEqual({ url: "discord://42/abc-DEF_1" });
    expect(channelUrl("discord", { webhook: "https://example.com/hook" })).toHaveProperty("error");
  });

  it("builds an SMTP URL with the secrets encoded", () => {
    expect(
      channelUrl("email", {
        to: "ada@example.com",
        host: "smtp.example.com",
        port: "587",
        user: "ada@example.com",
        password: "p&ss word",
      }),
    ).toEqual({
      url: "mailtos://smtp.example.com:587?user=ada%40example.com&pass=p%26ss%20word&from=ada%40example.com&to=ada%40example.com",
    });
  });

  it("uses ntfy.sh unless another server is given", () => {
    expect(channelUrl("ntfy", { topic: "home-alerts" })).toEqual({
      url: "ntfys://ntfy.sh/home-alerts",
    });
    expect(channelUrl("ntfy", { topic: "t", server: "http://ntfy.lan/" })).toEqual({
      url: "ntfy://ntfy.lan/t",
    });
  });

  it("names the first missing field", () => {
    expect(channelUrl("email", { to: "a@b.co" })).toEqual({ error: 'Fill in "SMTP server".' });
  });

  it("takes any Apprise URL as it is", () => {
    expect(channelUrl("other", { url: "gotify://host/token" })).toEqual({
      url: "gotify://host/token",
    });
    expect(channelUrl("other", { url: "not a url" })).toHaveProperty("error");
  });
});

describe("reminderSummary", () => {
  const on = { enabled: true, sending: true, daysBefore: [1, 30, 7] };

  it("names each service once, with the days before", () => {
    expect(
      reminderSummary(on, [{ scheme: "tgram" }, { scheme: "discord" }, { scheme: "tgram" }]),
    ).toEqual({
      state: "on",
      text: "Reminders go to Telegram and Discord 30, 7 and 1 days before.",
      short: "Reminders active via Telegram and Discord",
    });
    expect(reminderSummary({ ...on, daysBefore: [] }, [{ scheme: "mailtos" }]).text).toBe(
      "Reminders go to e-mail.",
    );
  });

  it("says plainly when nothing will be sent", () => {
    expect(reminderSummary({ ...on, sending: false }, [{ scheme: "tgram" }]).state).toBe(
      "cannot-send",
    );
    expect(reminderSummary({ ...on, enabled: false }, [{ scheme: "tgram" }]).state).toBe("off");
    expect(reminderSummary(on, []).state).toBe("no-channel");
  });

  it("shows an unknown scheme as it is", () => {
    expect(channelName("pushover")).toBe("pushover");
    expect(channelName("ntfys")).toBe("ntfy");
  });
});
