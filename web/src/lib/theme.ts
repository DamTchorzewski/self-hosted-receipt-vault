import { ref } from "vue";

export type Theme = "light" | "dark";

const STORAGE_KEY = "ownledger.theme";

function initial(): Theme {
  return document.documentElement.classList.contains("dark") ? "dark" : "light";
}

/** The current theme; public/theme-init.js has already applied it before the app mounted. */
export const theme = ref<Theme>(initial());

export function setTheme(next: Theme): void {
  theme.value = next;
  document.documentElement.classList.toggle("dark", next === "dark");
  localStorage.setItem(STORAGE_KEY, next);
}

export function toggleTheme(): void {
  setTheme(theme.value === "dark" ? "light" : "dark");
}
