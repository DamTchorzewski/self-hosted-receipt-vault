# Build the web app with Vue 3 and ship it inside the API image

Status: accepted
Date: 2026-12-14

## Context

The plan proposed Vue 3 so the design-system work is shared with FrameCraft, and allowed another framework to be
proposed before M3. The web app is a PWA used from a phone (camera upload) and a desktop (review, items, calendar).

## Decision

- Vue 3 + TypeScript + Vite in `web/`, Tailwind CSS 4 with components in the shadcn-vue style on Reka UI,
  TanStack Query, Vue Router, vite-plugin-pwa.
- The API client is typed from the OpenAPI contract (`web/src/api/openapi.json` → `schema.d.ts` with
  openapi-typescript, called through openapi-fetch); an integration test fails when the committed contract and
  the API differ.
- The built app is copied into the API's static resources (`-PwebDist`), so one image serves both and the session
  cookie stays same-origin (no CORS).
- Tests: Vitest for logic, Playwright with axe-core (desktop and mobile, light and dark) for the pages.

## Consequences

- No framework reason to change before M3 was found: Vue covers the PWA, the review form and the charts.
- One origin, one image; the front end cannot be deployed separately (not needed).

## Alternatives considered

- **Angular** (WealthLab's stack): heavier for a PWA of this size; sharing with FrameCraft matters more.
- **Server-rendered templates (Thymeleaf + htmx)**: one language, but a camera capture flow, offline shell and
  rich review form are easier in a SPA.
- **React**: no advantage over Vue for this product, and no shared design system.
