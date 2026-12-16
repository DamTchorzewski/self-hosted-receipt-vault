// Runs on `git commit` (husky pre-commit) for the staged files only.
const quote = (files) => files.map((file) => JSON.stringify(file)).join(" ");

const config = {
  "*.{md,json,yml,yaml,css,html,mjs,js}": "prettier --write",
  // ESLint and its config live in web/.
  "web/**/*.{ts,vue}": (files) => [
    `pnpm --filter @ownledger/web exec eslint --fix ${quote(files)}`,
    `prettier --write ${quote(files)}`,
  ],
  // Spotless formats the whole backend at once (it is fast with the Gradle daemon): no file list.
  "backend/**/*.{java,kts}": () => "node scripts/gradle.mjs spotlessApply -q",
};

export default config;
