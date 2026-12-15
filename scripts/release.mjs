#!/usr/bin/env node
// Prepares a release (standards/release.md, step 2): on an up-to-date `develop` with a clean tree, writes the version
// into every file that carries it, regenerates CHANGELOG.md with git-cliff, adds docs/releases/v<version>.md from the
// template when it is missing, commits `chore(release): v<version>` on `chore/release-v<version>`, pushes it and opens
// the pull request into `develop`. After it is merged, the release PR `develop` → `main` publishes the version.
// Usage: pnpm release 1.2.0
import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs";

const version = process.argv[2] ?? "";
const run = (command, ...args) => execFileSync(command, args, { encoding: "utf8" }).trim();
const fail = (message) => {
  console.error(`release: ${message}`);
  process.exit(1);
};

if (!/^\d+\.\d+\.\d+$/.test(version)) fail(`"${version}" is not a version such as 1.2.0`);
if (run("git", "status", "--porcelain")) fail("the working tree is not clean");
run("git", "fetch", "--quiet", "--tags", "origin");
if (run("git", "rev-parse", "--abbrev-ref", "HEAD") !== "develop") fail("run it on develop");
if (run("git", "rev-parse", "HEAD") !== run("git", "rev-parse", "origin/develop"))
  fail("develop is not up to date");
if (run("git", "tag", "--list", `v${version}`)) fail(`the tag v${version} exists already`);
const newer = (a, b) => {
  const [x, y] = [a, b].map((v) => v.split(".").map(Number));
  return x[0] - y[0] || x[1] - y[1] || x[2] - y[2];
};
const last = run("git", "tag", "--list", "v*.*.*", "--sort=-v:refname")
  .split("\n")
  .find((tag) => /^v\d+\.\d+\.\d+$/.test(tag));
if (last && newer(version, last.slice(1)) <= 0) fail(`${version} is not higher than ${last}`);

const branch = `chore/release-v${version}`;
run("git", "switch", "--quiet", "-c", branch);

const gradle = readFileSync("gradle.properties", "utf8");
if (!/^version=.*$/m.test(gradle)) fail("gradle.properties has no version=");
writeFileSync("gradle.properties", gradle.replace(/^version=.*$/m, `version=${version}`));
for (const file of ["package.json", "web/package.json"]) {
  const text = readFileSync(file, "utf8");
  if (!/"version": "[^"]*"/.test(text)) fail(`${file} has no version`);
  writeFileSync(file, text.replace(/"version": "[^"]*"/, `"version": "${version}"`));
}
execFileSync("node", ["scripts/release-version.mjs", `v${version}`], { stdio: "inherit" });

execFileSync("pnpm", ["exec", "git-cliff", "--tag", `v${version}`, "-o", "CHANGELOG.md"], {
  stdio: "inherit",
  shell: process.platform === "win32",
});
const notes = `docs/releases/v${version}.md`;
if (!existsSync(notes)) {
  mkdirSync("docs/releases", { recursive: true });
  writeFileSync(
    notes,
    `# OwnLedger ${version}\n\n## Highlights\n\n- \n\n## Upgrade notes\n\n- Back up first (docs/deployment.md), then \`docker compose pull && docker compose up -d\`.\n`,
  );
  console.log(`release: wrote ${notes}; fill in the highlights before merging`);
}
execFileSync("pnpm", ["exec", "prettier", "--write", "CHANGELOG.md", notes], {
  stdio: "inherit",
  shell: process.platform === "win32",
});

run("git", "add", "gradle.properties", "package.json", "web/package.json", "CHANGELOG.md", notes);
run(
  "git",
  "commit",
  "--quiet",
  "-m",
  `chore(release): v${version}`,
  "-m",
  `- Version ${version} in every file\n- CHANGELOG.md from git-cliff\n- Release notes in ${notes}`,
);
run("git", "push", "--quiet", "-u", "origin", branch);
const url = run(
  "gh",
  "pr",
  "create",
  "--base",
  "develop",
  "--head",
  branch,
  "--title",
  `chore(release): v${version}`,
  "--body",
  `## What\n\n- Version ${version}, CHANGELOG.md and ${notes}.\n\n## Why\n\nThe release commit of v${version} (standards/release.md, step 2).\n\n## Checked\n\n- \`node scripts/release-version.mjs v${version}\`\n\n## Heads-up\n\n- After this is merged, the release PR \`develop\` → \`main\` publishes the version.`,
);
console.log(`release: ${url}`);
