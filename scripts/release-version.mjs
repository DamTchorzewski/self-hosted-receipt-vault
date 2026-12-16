// Prints the version the release commit carries, after checking every file that holds it agrees
// (standards/release.md): gradle.properties, package.json and web/package.json. With a tag argument it also checks
// the tag repeats it; a pre-release tag (v1.0.0-rc.1) is a candidate of the commit that becomes 1.0.0.
// Usage: node scripts/release-version.mjs [v1.2.0]
import { readFileSync } from "node:fs";

const versions = [
  [
    "gradle.properties",
    readFileSync("gradle.properties", "utf8")
      .match(/^version=(.+)$/m)?.[1]
      ?.trim(),
  ],
  ["package.json", JSON.parse(readFileSync("package.json", "utf8")).version],
  ["web/package.json", JSON.parse(readFileSync("web/package.json", "utf8")).version],
];
const version = versions[0][1];
const fail = (message) => {
  console.error(message);
  process.exit(1);
};
for (const [file, value] of versions) {
  if (value !== version) fail(`${file} has version ${value}, gradle.properties has ${version}.`);
}
const tag = process.argv[2];
if (tag !== undefined) {
  if (!/^v\d+\.\d+\.\d+(-[0-9A-Za-z.]+)?$/.test(tag))
    fail(`"${tag}" is not a version tag such as v1.2.0.`);
  if (tag.slice(1).replace(/-.*$/, "") !== version)
    fail(`The tag ${tag} does not match version ${version}.`);
}
console.log(version);
