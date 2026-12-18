#!/usr/bin/env node
// Raw screenshots for the README boards, from an instance seeded by scripts/demo-seed.mjs: desktop at 1440x900
// scale 2, phone at 390x844 scale 3, dark theme. Then `pnpm readme:showcase` frames them.
//
//   node scripts/readme-shots.mjs [http://localhost:18090] [out]      (Playwright's Chromium from web/)
import { mkdirSync, readFileSync } from "node:fs";
import { createRequire } from "node:module";

const require = createRequire(new URL("../web/package.json", import.meta.url));
const { chromium } = require("@playwright/test");

const account = JSON.parse(readFileSync("build/demo/account.json", "utf8"));
const base = (process.argv[2] ?? account.base).replace(/\/$/, "");
const out = process.argv[3] ?? ".scratch/readme-shots";
mkdirSync(out, { recursive: true });

const desktop = { viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2 };
const phone = {
  viewport: { width: 390, height: 844 },
  deviceScaleFactor: 3,
  isMobile: true,
  hasTouch: true,
};
const browser = await chromium.launch();

async function signedIn(device) {
  const context = await browser.newContext({
    ...device,
    baseURL: base,
    colorScheme: "dark",
    reducedMotion: "reduce",
  });
  await context.addInitScript(() => globalThis.localStorage.setItem("ownledger.theme", "dark"));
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
  await page.evaluate(() => globalThis.document.fonts.ready);
  await page.waitForTimeout(800); // charts finish their first animation
}

async function shoot(page, name, path) {
  if (path) await page.goto(path);
  await settle(page);
  await page.screenshot({ path: `${out}/${name}.png` });
  console.log(name);
}

const desk = await signedIn(desktop);
const space = (await (await desk.page.request.get("/api/me")).json()).spaces[0].id;
const list = async (path) =>
  (await (await desk.page.request.get(`/api/spaces/${space}/${path}`)).json()).items;
const laptops = await list("documents?q=laptop");
const laptopInvoice = laptops.find((d) => d.kind === "INVOICE") ?? laptops[0];
const car = (await list("items")).find((i) => i.name === "Family car");

for (const [name, path] of [
  ["desk-overview", "/"],
  ["desk-document", `/documents/${laptopInvoice.id}`],
  ["desk-item", `/items/${car.id}`],
  ["desk-warranties", "/warranties?view=calendar"],
  ["desk-items", "/items"],
  ["desk-inbox", "/inbox"],
  ["desk-search", "/search?q=pi%C5%82y"],
  ["desk-system", "/system"],
])
  await shoot(desk.page, name, path);
await desk.context.close();

const mob = await signedIn(phone);
await shoot(mob.page, "mob-overview", "/");
await shoot(mob.page, "mob-document", `/documents/${laptopInvoice.id}`);
await shoot(mob.page, "mob-item", `/items/${car.id}`);
// The phone's lime "Scan receipt" button opens the full-screen scan; without a camera in the browser it takes a
// chosen photo, straightens it full screen, reads it and shows what was read with "Save to vault". Last, as it adds
// a document.
await mob.page.goto("/");
await mob.page.getByTestId("scan-button").click();
await mob.page.getByTestId("scan-choose-input").setInputFiles("build/demo/photo-receipt.jpg");
await mob.page
  .getByRole("dialog", { name: "Straighten the photo" })
  .getByText("edges were found")
  .waitFor();
await shoot(mob.page, "mob-capture");
await mob.page.getByRole("button", { name: "Use straightened" }).click();
await mob.page.getByRole("heading", { name: "AI receipt analysis" }).waitFor({ timeout: 120_000 });
await shoot(mob.page, "mob-scan");
await mob.context.close();
await browser.close();
