#!/usr/bin/env node
// Takes the README screenshots from a running instance seeded by scripts/demo-seed.mjs, in the light and the dark
// theme, into docs/images/screenshots/<view>-<theme>.png; scripts/hero-gif.py makes the hero GIF from them.
//
//   node scripts/readme-images.mjs [http://localhost:18090]      (Playwright's Chromium from web/)
import { mkdirSync, readFileSync } from "node:fs";
import { createRequire } from "node:module";

const require = createRequire(new URL("../web/package.json", import.meta.url));
const { chromium, devices } = require("@playwright/test");

const account = JSON.parse(readFileSync("build/demo/account.json", "utf8"));
const base = (process.argv[2] ?? account.base).replace(/\/$/, "");
const out = "docs/images/screenshots";
mkdirSync(out, { recursive: true });

const browser = await chromium.launch();

async function signedIn(theme, device) {
  const context = await browser.newContext({ ...device, baseURL: base, colorScheme: theme });
  await context.addInitScript((value) => localStorage.setItem("ownledger.theme", value), theme);
  const page = await context.newPage();
  await page.goto("/sign-in");
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Password").fill(account.password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await page.getByRole("heading", { level: 1, name: "Overview" }).waitFor();
  return { context, page };
}

async function settle(page) {
  await page.waitForLoadState("networkidle");
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(600); // charts finish their first animation
}

const desktop = { viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1 };

for (const theme of ["light", "dark"]) {
  const { context, page } = await signedIn(theme, desktop);
  const space = (await (await page.request.get("/api/me")).json()).spaces[0].id;
  const list = async (path) =>
    (await (await page.request.get(`/api/spaces/${space}/${path}`)).json()).items;
  const laptopInvoice =
    (await list("documents?q=laptop")).find((d) => d.kind === "INVOICE") ??
    (await list("documents?q=laptop"))[0];
  const car = (await list("items")).find((i) => i.name === "Family car");

  const views = [
    ["overview", "/"],
    ["inbox", "/inbox"],
    ["documents", "/documents"],
    ["document", `/documents/${laptopInvoice.id}`],
    ["items", "/items"],
    ["item", `/items/${car.id}`],
    ["warranties", "/warranties?view=calendar"],
    ["search", "/search?q=pi%C5%82y"],
  ];
  for (const [name, path] of views) {
    await page.goto(path);
    await settle(page);
    await page.screenshot({ path: `${out}/${name}-${theme}.png` });
    console.log(`${name}-${theme}`);
  }
  await context.close();

  // The phone: a receipt photographed and straightened before upload, and the item page.
  const phone = await signedIn(theme, devices["Pixel 7"]);
  await phone.page.goto("/inbox");
  await settle(phone.page);
  await phone.page.getByTestId("camera-input").setInputFiles("build/demo/photo-receipt.jpg");
  await phone.page
    .getByRole("dialog", { name: "Straighten the photo" })
    .getByText("edges were found")
    .waitFor();
  await phone.page.waitForTimeout(400);
  await phone.page.screenshot({ path: `${out}/capture-${theme}.png` });
  console.log(`capture-${theme}`);
  await phone.page.keyboard.press("Escape");
  await phone.page.goto(`/items/${car.id}`);
  await settle(phone.page);
  await phone.page.screenshot({ path: `${out}/item-phone-${theme}.png` });
  console.log(`item-phone-${theme}`);
  await phone.context.close();
}

await browser.close();
