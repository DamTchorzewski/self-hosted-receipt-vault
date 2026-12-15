import { fileURLToPath, URL } from "node:url";
import tailwindcss from "@tailwindcss/vite";
import vue from "@vitejs/plugin-vue";
import { defineConfig } from "vite";
import { VitePWA } from "vite-plugin-pwa";

// The API runs on :8080 (`pnpm dev:api`); the dev server forwards /api, /actuator and the OpenAPI docs to it.
const api = process.env.OWNLEDGER_API_URL || "http://localhost:8080";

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
  build: {
    sourcemap: false,
  },
});
