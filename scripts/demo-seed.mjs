#!/usr/bin/env node
// Fills an empty OwnLedger instance with a made-up household for the README screenshots and the hero GIF
// (scripts/readme-images.mjs): one account, receipts read by the instance itself (OCR and the rules), most of them
// confirmed, items with their expenses, and a car insurance and inspection. Everything is invented.
//
//   python scripts/demo-receipts.py && node scripts/demo-seed.mjs http://localhost:18080
//
// The account is demo@example.test with a random password written to build/demo/account.json (never printed).
import { randomBytes } from "node:crypto";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import path from "node:path";

const base = (process.argv[2] ?? "http://localhost:18080").replace(/\/$/, "");
const fixtures = "backend/src/integrationTest/resources/fixtures";
const cookies = new Map();

function remember(response) {
  for (const header of response.headers.getSetCookie()) {
    const [pair] = header.split(";");
    const [name, ...value] = pair.split("=");
    cookies.set(name.trim(), value.join("="));
  }
}

async function call(method, url, body) {
  const headers = { Cookie: [...cookies].map(([k, v]) => `${k}=${v}`).join("; ") };
  const xsrf = cookies.get("XSRF-TOKEN");
  if (xsrf) headers["X-XSRF-TOKEN"] = decodeURIComponent(xsrf);
  let payload = body;
  if (body && !(body instanceof FormData)) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const response = await fetch(`${base}${url}`, { method, headers, body: payload });
  remember(response);
  if (!response.ok)
    throw new Error(`${method} ${url}: ${response.status} ${await response.text()}`);
  return response.status === 204 ? undefined : response.json();
}

const sleep = (ms) => new Promise((done) => setTimeout(done, ms));

// Sign up the first account of the instance.
const options = await call("GET", "/api/auth/options");
if (options.signup !== "FIRST_ACCOUNT")
  throw new Error("the instance already has accounts; seed an empty one");
const account = { email: "demo@example.test", password: randomBytes(18).toString("base64url") };
mkdirSync("build/demo", { recursive: true });
writeFileSync("build/demo/account.json", JSON.stringify({ ...account, base }, null, 2));
await call("POST", "/api/auth/signup", { ...account, displayName: "Ada Nowak" });
const me = await call("GET", "/api/me");
const space = me.spaces[0].id;
await call("PATCH", `/api/spaces/${space}`, { name: "Home", currency: "PLN" });
const api = `/api/spaces/${space}`;

async function upload(file, name, type) {
  const form = new FormData();
  form.append("file", new Blob([readFileSync(file)], { type }), name);
  return (await call("POST", `${api}/documents`, form)).id;
}

const docs = {
  saw: await upload(path.join(fixtures, "receipt-pl.png"), "Paragon ŻURAW piła.png", "image/png"),
  laptop: await upload("build/demo/faktura-laptop.png", "Faktura laptop Vertex.png", "image/png"),
  mower: await upload(
    "build/demo/karta-gwarancyjna-kosiarka.png",
    "Karta gwarancyjna kosiarka.png",
    "image/png",
  ),
  headphones: await upload(
    "build/demo/receipt-headphones.png",
    "Headphones receipt.png",
    "image/png",
  ),
  espresso: await upload(
    "build/demo/warranty-espresso-machine.png",
    "Espresso machine warranty.png",
    "image/png",
  ),
  car: await upload("build/demo/faktura-serwis-auta.png", "Faktura serwis auta.png", "image/png"),
  invoice: await upload(
    path.join(fixtures, "invoice-en.pdf"),
    "Harbour Lane invoice.pdf",
    "application/pdf",
  ),
};

// Wait until every document is read and its details extracted.
const extractions = {};
for (const [key, id] of Object.entries(docs)) {
  for (let wait = 0; ; wait++) {
    if (wait > 120) throw new Error(`${key} was not read in time`);
    const document = await call("GET", `${api}/documents/${id}`);
    if (document.status === "FAILED") throw new Error(`${key} failed: ${document.failure}`);
    if (document.status === "READY") {
      const answer = await fetch(`${base}${api}/documents/${id}/extraction`, {
        headers: { Cookie: [...cookies].map(([k, v]) => `${k}=${v}`).join("; ") },
      });
      if (answer.ok) {
        extractions[key] = await answer.json();
        break;
      }
    }
    await sleep(1000);
  }
  console.log(`read ${key}`);
}

// Confirm what was read, as a person would after a look (two are left in the inbox to review).
function confirmation(view) {
  const f = view.fields;
  const value = (finding) => finding?.value ?? undefined;
  return {
    vendor: value(f.vendor),
    taxId: value(f.taxId),
    number: value(f.number),
    date: value(f.date),
    total: value(f.total),
    currency: value(f.currency),
    vat: value(f.vat),
    warrantyMonths: f.warrantyMonths?.value ? Number(f.warrantyMonths.value) : undefined,
    product: value(f.product),
    serialNumber: value(f.serialNumber),
    lines: (f.lines?.items ?? []).map(({ name, quantity, unitPrice, amount }) => ({
      name,
      quantity,
      unitPrice,
      amount,
    })),
  };
}
for (const key of ["saw", "laptop", "headphones", "espresso", "car"]) {
  await call("PUT", `${api}/documents/${docs[key]}/extraction`, confirmation(extractions[key]));
}
await call("PATCH", `${api}/documents/${docs.car}`, { tags: ["car"] });
await call("PATCH", `${api}/documents/${docs.saw}`, { tags: ["garden", "tools"] });

// Items, with what they cost since.
async function item(input, expenses = []) {
  const created = await call("POST", `${api}/items`, input);
  for (const expense of expenses)
    await call("POST", `${api}/items/${created.id}/expenses`, expense);
  return created.id;
}
const straight = (lifeMonths, residual) => ({
  depreciation: "STRAIGHT_LINE",
  lifeMonths,
  residual,
});

await item({
  name: "Piła łańcuchowa",
  category: "TOOL",
  purchasedOn: "2026-03-03",
  price: 649,
  documentId: docs.saw,
  ...straight(60, 100),
});
await item(
  {
    name: "Laptop Vertex 15 Pro",
    category: "ELECTRONICS",
    purchasedOn: "2026-04-22",
    price: 4299,
    documentId: docs.laptop,
    serialNumber: "VX15-2604-8812",
    ...straight(36, 800),
  },
  [
    { spentOn: "2026-06-10", category: "UPGRADE", amount: 389, description: "32 GB of memory" },
    {
      spentOn: "2026-11-02",
      category: "SERVICE",
      amount: 150,
      description: "Cleaning and new thermal paste",
    },
  ],
);
await item({
  name: "Kosiarka elektryczna KE-38",
  category: "TOOL",
  purchasedOn: "2026-05-14",
  price: 1199,
  documentId: docs.mower,
  serialNumber: "KE38-2026-004417",
  ...straight(72, 150),
});
await item({
  name: "Wireless headphones WH-40",
  category: "ELECTRONICS",
  purchasedOn: "2026-01-19",
  price: 89.99,
  currency: "EUR",
  documentId: docs.headphones,
  ...straight(36, 10),
});
await item(
  {
    name: "Espresso machine Barista One",
    category: "APPLIANCE",
    purchasedOn: "2026-03-08",
    price: 2499,
    documentId: docs.espresso,
    serialNumber: "BO2-55K-19302",
    ...straight(84, 300),
  },
  [
    {
      spentOn: "2026-06-30",
      category: "ENERGY",
      amount: 42,
      description: "Electricity, first quarter",
    },
    {
      spentOn: "2026-09-30",
      category: "ENERGY",
      amount: 45,
      description: "Electricity, second quarter",
    },
    {
      spentOn: "2026-10-15",
      category: "SERVICE",
      amount: 120,
      description: "Descaling and new seals",
    },
  ],
);
const car = await item(
  {
    name: "Family car",
    category: "VEHICLE",
    purchasedOn: "2023-06-01",
    price: 64000,
    depreciation: "DECLINING_BALANCE",
    ratePercent: 15,
    residual: 12000,
    notes: "Bought used, 48 000 km.",
  },
  [
    { spentOn: "2024-11-05", category: "PARTS", amount: 1200, description: "Winter tyres" },
    { spentOn: "2025-05-20", category: "SERVICE", amount: 890, description: "Timing belt" },
    {
      spentOn: "2026-01-10",
      category: "INSURANCE",
      amount: 2140,
      description: "Insurance for a year",
    },
    {
      spentOn: "2026-05-18",
      category: "SERVICE",
      amount: 575,
      description: "Oil change and front brake pads",
      documentId: docs.car,
    },
    { spentOn: "2026-11-20", category: "ENERGY", amount: 610, description: "Fuel, November" },
  ],
);

await call("POST", `${api}/coverages`, {
  kind: "INSURANCE",
  title: "Car insurance",
  itemId: car,
  startsOn: "2026-01-10",
  endsOn: "2027-01-09",
  repeatMonths: 12,
  provider: "Your insurer",
});
await call("POST", `${api}/coverages`, {
  kind: "INSPECTION",
  title: "Technical inspection",
  itemId: car,
  startsOn: "2025-12-29",
  endsOn: "2026-12-29",
  repeatMonths: 12,
});

// Reminders by e-mail to the made-up account: the overview and item pages show where they go. The SMTP server does
// not exist, so nothing leaves the machine; a due reminder lands in the delivery log as failed.
await call("POST", "/api/me/notifications/channels", {
  name: "E-mail",
  url: "mailtos://smtp.example.test?user=demo%40example.test&pass=demo&from=demo%40example.test&to=demo%40example.test",
});
await call("PUT", "/api/me/notifications/settings", {
  enabled: true,
  zone: "Europe/Warsaw",
  remindAt: "09:00",
  daysBefore: [30, 7, 1],
  kinds: ["WARRANTY", "STATUTORY", "INSURANCE", "INSPECTION", "SERVICE"],
});

console.log(
  `seeded ${base}: ${Object.keys(docs).length} documents, 6 items (account in build/demo/account.json)`,
);
