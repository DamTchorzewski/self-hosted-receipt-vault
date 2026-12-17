/**
 * Apprise URLs built from the few fields a person knows (a bot token and a chat, a Discord webhook, a mailbox), so
 * nobody has to learn the URL syntax for the common channels. "Other" takes any Apprise URL as it is.
 */

export type ChannelKind = "telegram" | "discord" | "email" | "ntfy" | "other";

export interface ChannelField {
  key: string;
  label: string;
  hint?: string;
  type?: "text" | "password" | "email" | "url" | "number";
  /** Left empty, the URL is built without it. */
  optional?: boolean;
}

export const CHANNEL_KINDS: { value: ChannelKind; label: string; fields: ChannelField[] }[] = [
  {
    value: "telegram",
    label: "Telegram",
    fields: [
      { key: "token", label: "Bot token", type: "password", hint: "From @BotFather." },
      {
        key: "chat",
        label: "Chat id",
        hint: "Your user or group id; write to the bot once first.",
      },
    ],
  },
  {
    value: "discord",
    label: "Discord",
    fields: [
      {
        key: "webhook",
        label: "Webhook URL",
        type: "url",
        hint: "Channel settings > Integrations > Webhooks > Copy URL.",
      },
    ],
  },
  {
    value: "email",
    label: "E-mail",
    fields: [
      { key: "to", label: "Send to", type: "email" },
      { key: "host", label: "SMTP server", hint: "Such as smtp.example.com." },
      { key: "port", label: "Port", type: "number", optional: true, hint: "Empty = 465 (TLS)." },
      { key: "user", label: "SMTP user", hint: "Often the sending address." },
      { key: "password", label: "SMTP password", type: "password" },
    ],
  },
  {
    value: "ntfy",
    label: "ntfy",
    fields: [
      { key: "topic", label: "Topic" },
      { key: "server", label: "Server", optional: true, hint: "Empty = ntfy.sh." },
    ],
  },
  {
    value: "other",
    label: "Other (Apprise URL)",
    fields: [
      {
        key: "url",
        label: "Apprise URL",
        hint: "Gotify, Signal, Slack, Matrix, a webhook… see the Apprise wiki.",
      },
    ],
  },
];

const enc = encodeURIComponent;
const DISCORD_WEBHOOK =
  /^https:\/\/(?:ptb\.|canary\.)?(?:discord|discordapp)\.com\/api\/webhooks\/(\d+)\/([\w-]+)\/?$/;

/** The Apprise URL for these fields, or the reason it cannot be built yet. */
export function channelUrl(
  kind: ChannelKind,
  fields: Record<string, string>,
): { url: string } | { error: string } {
  const value = (key: string) => (fields[key] ?? "").trim();
  const definition = CHANNEL_KINDS.find((k) => k.value === kind);
  const missing = definition?.fields.find((f) => !f.optional && !value(f.key));
  if (missing) return { error: `Fill in "${missing.label}".` };
  switch (kind) {
    case "telegram": {
      if (!/^\d+:[\w-]+$/.test(value("token")))
        return { error: "A bot token looks like 123456:ABC-xyz." };
      if (!/^-?\d+$|^@\w+$/.test(value("chat")))
        return { error: "A chat id is a number (or @channel)." };
      return { url: `tgram://${value("token")}/${enc(value("chat"))}` };
    }
    case "discord": {
      const match = DISCORD_WEBHOOK.exec(value("webhook"));
      if (!match) return { error: "This is not a Discord webhook URL." };
      return { url: `discord://${match[1]}/${match[2]}` };
    }
    case "email": {
      const port = value("port");
      if (port && !/^\d{1,5}$/.test(port)) return { error: "A port is a number." };
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value("to")))
        return { error: "This is not an e-mail address." };
      const host = value("host").replace(/^\w+:\/\//, "");
      const sender = value("user").includes("@") ? value("user") : value("to");
      const query = [
        `user=${enc(value("user"))}`,
        `pass=${enc(value("password"))}`,
        `from=${enc(sender)}`,
        `to=${enc(value("to"))}`,
      ].join("&");
      return { url: `mailtos://${host}${port ? `:${port}` : ""}?${query}` };
    }
    case "ntfy": {
      const server =
        value("server")
          .replace(/^https?:\/\//, "")
          .replace(/\/+$/, "") || "ntfy.sh";
      const insecure = value("server").startsWith("http://");
      return { url: `${insecure ? "ntfy" : "ntfys"}://${server}/${enc(value("topic"))}` };
    }
    case "other": {
      if (!/^[a-zA-Z][a-zA-Z0-9+.-]*:\/\/.+/.test(value("url")))
        return { error: "An Apprise URL starts with a scheme, such as gotify://." };
      return { url: value("url") };
    }
  }
}

const SCHEME_NAMES: Record<string, string> = {
  tgram: "Telegram",
  telegram: "Telegram",
  discord: "Discord",
  mailto: "e-mail",
  mailtos: "e-mail",
  ntfy: "ntfy",
  ntfys: "ntfy",
  gotify: "Gotify",
  gotifys: "Gotify",
  slack: "Slack",
  matrix: "Matrix",
  matrixs: "Matrix",
  signal: "Signal",
  signals: "Signal",
  json: "a webhook",
  jsons: "a webhook",
  form: "a webhook",
  forms: "a webhook",
  xml: "a webhook",
  xmls: "a webhook",
};

/** The service a channel's Apprise scheme sends to, for people: `tgram` is Telegram. */
export function channelName(scheme: string): string {
  return SCHEME_NAMES[scheme.toLowerCase()] ?? scheme;
}

/** "Telegram", "Telegram and Discord", "Telegram, Discord and e-mail", each service once. */
export function joinNames(names: string[]): string {
  const unique = [...new Set(names)];
  if (unique.length <= 1) return unique[0] ?? "";
  return `${unique.slice(0, -1).join(", ")} and ${unique.at(-1)}`;
}

export type ReminderState = "on" | "off" | "no-channel" | "cannot-send";

/**
 * Where the signed-in person's reminders go, from their real settings and channels: on (and where to), switched off,
 * on without a channel, or a server that cannot send at all (no Apprise).
 */
export function reminderSummary(
  settings: { enabled: boolean; sending: boolean; daysBefore: number[] },
  channels: { scheme: string }[],
): { state: ReminderState; text: string; short?: string } {
  if (!settings.sending)
    return { state: "cannot-send", text: "This server cannot send reminders yet." };
  if (!settings.enabled) return { state: "off", text: "Reminders are switched off." };
  if (!channels.length) return { state: "no-channel", text: "Reminders have nowhere to go yet." };
  const where = joinNames(channels.map((c) => channelName(c.scheme)));
  const days = [...settings.daysBefore].sort((a, b) => b - a);
  const when = days.length ? ` ${joinNames(days.map(String))} days before` : "";
  return {
    state: "on",
    text: `Reminders go to ${where}${when}.`,
    short: `Reminders active via ${where}`,
  };
}
