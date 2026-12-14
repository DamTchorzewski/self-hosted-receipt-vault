#!/usr/bin/env node
// Proves that `docker compose up -d` works on a clean machine: starts docker-compose.yml as a throw-away project
// (own volumes, an empty env file instead of a local .env), waits until the app is healthy, checks the API and
// the web app, then removes everything. `pnpm test:stack`; CI runs it on main (build.yml).
//
// The image must exist locally: OWNLEDGER_VERSION picks its tag (default `dev`, as `pnpm build:image` tags it).
import { spawnSync } from "node:child_process";
import { writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";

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

console.log(`- Stack: healthy, version ${info.version}, web app served on a client route`);
compose("down", "-v", "--remove-orphans");
