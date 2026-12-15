import { fileURLToPath, URL } from "node:url";
import tailwindcss from "@tailwindcss/vite";
import vue from "@vitejs/plugin-vue";
import { defineConfig } from "vite";
import { VitePWA } from "vite-plugin-pwa";

// The API runs on :8080 (`pnpm dev:api`); the dev server forwards /api, /actuator and the OpenAPI docs to it.
const api = process.env.OWNLEDGER_API_URL || "http://localhost:8080";

// The Content Security Policy the API sends (SecurityHeaders.java); the preview, which the e2e tests run against,
// sends it too, so a page that breaks it fails there. SecurityHeadersTest keeps the two the same.
const contentSecurityPolicy =
  "default-src 'self'; script-src 'self'; style-src 'self';" +
  " style-src-attr 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self';" +
  " media-src 'self' blob:; worker-src 'self'; manifest-src 'self'; frame-src 'self'; object-src 'none';" +
  " base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

export default defineConfig({
  plugins: [
    vue(),
    tailwindcss(),
    VitePWA({
      registerType: "autoUpdate",
      injectRegister: "script-defer",
      manifest: {
        name: "OwnLedger",
        short_name: "OwnLedger",
        description: "Receipts, warranties and the things you own.",
        theme_color: "#171512",
        background_color: "#0f0e0c",
        display: "standalone",
        start_url: "/",
        icons: [
          { src: "/icon.svg", sizes: "any", type: "image/svg+xml", purpose: "any" },
          { src: "/icon-maskable.svg", sizes: "any", type: "image/svg+xml", purpose: "maskable" },
        ],
      },
      workbox: {
        // The API is never cached: receipts and money must be current.
        navigateFallbackDenylist: [/^\/api/, /^\/actuator/, /^\/v3/, /^\/swagger-ui/],
        runtimeCaching: [],
      },
    }),
  ],
  resolve: {
    alias: { "@": fileURLToPath(new URL("./src", import.meta.url)) },
  },
  server: {
    port: 5173,
    proxy: {
      "/api": api,
      "/actuator": api,
      "/v3": api,
      "/swagger-ui": api,
    },
  },
  preview: {
    headers: { "Content-Security-Policy": contentSecurityPolicy },
  },
  build: {
    sourcemap: false,
  },
});
