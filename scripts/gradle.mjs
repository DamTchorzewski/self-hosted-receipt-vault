#!/usr/bin/env node
// Runs the Gradle wrapper with the given arguments on any OS, so the package.json scripts work the same on
// Windows (gradlew.bat) and on Linux and macOS (./gradlew). Exits with Gradle's exit code.
import { spawnSync } from "node:child_process";
import { fileURLToPath } from "node:url";
import path from "node:path";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const windows = process.platform === "win32";
const wrapper = path.join(root, windows ? "gradlew.bat" : "gradlew");
const args = process.argv.slice(2);

const result = spawnSync(windows ? `"${wrapper}"` : wrapper, args, {
  cwd: root,
  stdio: "inherit",
  // A .bat file can only be started through the shell (Node >= 18.20.2).
  shell: windows,
});

if (result.error) {
  console.error(`- Gradle: could not start the wrapper: ${result.error.message}`);
  process.exit(1);
}
process.exit(result.status ?? 1);
