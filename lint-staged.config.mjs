// Runs on `git commit` (husky pre-commit) for the staged files only.
const config = {
  "*.{md,json,yml,yaml,css,html,mjs,js}": "prettier --write",
  "web/**/*.{ts,vue}": ["eslint --fix", "prettier --write"],
  // Spotless formats the whole backend at once (it is fast with the Gradle daemon): no file list.
  "backend/**/*.{java,kts}": () => "node scripts/gradle.mjs spotlessApply -q",
};

export default config;
