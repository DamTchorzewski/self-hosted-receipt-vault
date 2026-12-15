#!/usr/bin/env node
// Proves that `docker compose up -d` works on a clean machine: starts docker-compose.yml as a throw-away project
// (own volumes, an empty env file instead of a local .env), waits until the app is healthy, checks the API and
// the web app, reads a receipt, backs up and restores it (scripts/backup.sh, restore.sh), then removes everything.
// `pnpm test:stack`; CI runs it on main and develop (build.yml).
//
// The image must exist locally: OWNLEDGER_VERSION picks its tag (default `dev`, as `pnpm build:image` tags it).
import { spawnSync } from "node:child_process";
import { readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const project = `ownledger-smoke-${process.pid}`;
const port = process.env.SMOKE_PORT || "18080";
const envFile = path.join(tmpdir(), `${project}.env`);
writeFileSync(envFile, "");

const env = {
  ...process.env,
  OWNLEDGER_VERSION: process.env.OWNLEDGER_VERSION || "dev",
  OWNLEDGER_PORT: port,
};

function compose(...args) {
  return spawnSync("docker", ["compose", "-p", project, "--env-file", envFile, ...args], {
    env,
    stdio: "inherit",
  });
}

function fail(message) {
  console.error(`- Stack: ${message}`);
  compose("logs", "--no-color", "--tail", "80");
  compose("down", "-v", "--remove-orphans");
  process.exit(1);
}

async function get(url) {
  try {
    return await fetch(url);
  } catch {
    return undefined;
  }
}

const up = compose(
  "up",
  "-d",
  "--no-build",
  "--pull",
  "missing",
  "--wait",
  "--wait-timeout",
  "240",
  "app",
);
if (up.status !== 0) fail("the stack did not become healthy");

const base = `http://localhost:${port}`;
const health = await get(`${base}/actuator/health`);
if (!health?.ok) fail(`/actuator/health answered ${health?.status ?? "nothing"}`);

const info = await (await get(`${base}/api/system/info`))?.json();
if (info?.name !== "OwnLedger") fail(`/api/system/info answered ${JSON.stringify(info)}`);

const page = await get(`${base}/items`);
const html = page ? await page.text() : "";
if (!page?.ok || !html.includes('<div id="app">')) fail("/items did not serve the web app");

// The first account on a fresh instance: proves the session tables, the CSRF cookie and Argon2 in the image.
const options = await get(`${base}/api/auth/options`);
const xsrf = /XSRF-TOKEN=([^;]+)/.exec(options?.headers.get("set-cookie") ?? "")?.[1];
if ((await options?.json())?.signup !== "FIRST_ACCOUNT" || !xsrf)
  fail("/api/auth/options on a new instance");
const signup = await fetch(`${base}/api/auth/signup`, {
  method: "POST",
  headers: {
    "Content-Type": "application/json",
    Cookie: `XSRF-TOKEN=${xsrf}`,
    "X-XSRF-TOKEN": decodeURIComponent(xsrf),
  },
  body: JSON.stringify({
    email: "smoke@example.test",
    displayName: "Smoke test",
    password: "a smoke test password",
  }),
}).catch(() => undefined);
const session = /ownledger_session=([^;]+)/.exec(signup?.headers.get("set-cookie") ?? "")?.[1];
if (signup?.status !== 201 || !session) fail(`sign-up answered ${signup?.status ?? "nothing"}`);
const me = await fetch(`${base}/api/me`, { headers: { Cookie: `ownledger_session=${session}` } });
const spaceId = (await me.json())?.spaces?.[0]?.id;
if (!spaceId) fail("/api/me after sign-up has no space");

// A receipt photo read with OCR in the image: proves Tesseract with Polish, the job queue and the data volume.
const form = new FormData();
const photo = readFileSync(
  new URL("../backend/src/integrationTest/resources/fixtures/receipt-pl.png", import.meta.url),
);
form.append("file", new Blob([photo], { type: "image/png" }), "receipt-pl.png");
const upload = await fetch(`${base}/api/spaces/${spaceId}/documents`, {
  method: "POST",
  headers: {
    Cookie: `ownledger_session=${session}; XSRF-TOKEN=${xsrf}`,
    "X-XSRF-TOKEN": decodeURIComponent(xsrf),
  },
  body: form,
}).catch(() => undefined);
const documentId = upload?.status === 201 ? (await upload.json()).id : undefined;
if (!documentId) fail(`upload answered ${upload?.status ?? "nothing"}`);
let document;
for (let wait = 0; wait < 60 && document?.status !== "READY"; wait++) {
  if (wait > 0) await new Promise((done) => setTimeout(done, 1000));
  const answer = await fetch(`${base}/api/spaces/${spaceId}/documents/${documentId}`, {
    headers: { Cookie: `ownledger_session=${session}` },
  });
  document = await answer.json();
  if (document.status === "FAILED") fail(`the receipt was not read: ${document.failure}`);
}
if (document?.textSource !== "OCR" || !/ŻURAW/.test(document.content ?? ""))
  fail(`the receipt's text: ${JSON.stringify(document?.content ?? document?.status)}`);

// Backup and restore (scripts/backup.sh, restore.sh): the receipt deleted after the backup comes back, file and all.
const scripts = fileURLToPath(new URL(".", import.meta.url));
const backups = path.join(tmpdir(), `${project}-backups`);
const shell = (script, ...args) =>
  spawnSync("sh", [path.join(scripts, script), ...args], {
    env: { ...env, OWNLEDGER_COMPOSE: `docker compose -p ${project} --env-file ${envFile}` },
    stdio: "inherit",
  });
if (shell("backup.sh", backups).status !== 0) fail("backup.sh failed");
const archive = readdirSync(backups).find((name) => name.endsWith(".tar.gz"));
if (!archive) fail("backup.sh wrote no archive");
const removed = await fetch(`${base}/api/spaces/${spaceId}/documents/${documentId}`, {
  method: "DELETE",
  headers: {
    Cookie: `ownledger_session=${session}; XSRF-TOKEN=${xsrf}`,
    "X-XSRF-TOKEN": decodeURIComponent(xsrf),
  },
});
if (removed.status !== 204) fail(`deleting the receipt answered ${removed.status}`);
if (shell("restore.sh", path.join(backups, archive), "--yes").status !== 0)
  fail("restore.sh failed");
for (let wait = 0; wait < 60 && !(await get(`${base}/actuator/health`))?.ok; wait++) {
  await new Promise((done) => setTimeout(done, 1000));
}
const restored = await fetch(`${base}/api/spaces/${spaceId}/documents/${documentId}`, {
  headers: { Cookie: `ownledger_session=${session}` },
}).catch(() => fail("the app did not answer after the restore"));
if (restored.status !== 200) fail(`the restored receipt answered ${restored.status}`);
const original = await fetch(`${base}/api/spaces/${spaceId}/documents/${documentId}/file`, {
  headers: { Cookie: `ownledger_session=${session}` },
}).catch(() => fail("the restored file could not be fetched"));
const bytes = Buffer.from(await original.arrayBuffer());
if (original.status !== 200 || !bytes.equals(photo)) fail("the restored receipt's file differs");
rmSync(backups, { recursive: true, force: true });

console.log(
  `- Stack: healthy, version ${info.version}, web app served, first account signed in, receipt read with OCR,` +
    " backed up and restored",
);
compose("down", "-v", "--remove-orphans");
