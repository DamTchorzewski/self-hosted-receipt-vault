# Front end

The web app in `web/`: Vue 3, TypeScript, Vite, Tailwind CSS 4, TanStack Query, Vue Router, vite-plugin-pwa.
Why Vue: [ADR 0004](adr/0004-vue-front-end.md).

## Design direction: the archive

OwnLedger is where paper ends up, so the interface borrows from an archive rather than from a dashboard kit.

| Token    | Light     | Dark      | Use                                                         |
| -------- | --------- | --------- | ----------------------------------------------------------- |
| `board`  | `#e4e9ed` | `#10171e` | the archival box board: app background, sidebar             |
| `paper`  | `#fbfbf8` | `#17212b` | the sheet the current page is written on                    |
| `ink`    | `#1b2633` | `#e2e8ee` | text; `ink-soft` for secondary text                         |
| `carbon` | `#1f3a5f` | `#9db4ea` | carbon-copy blue: primary actions, links, the current place |
| `manila` | `#e8cd84` | `#d6b866` | manila folder: "needs your review"                          |
| `stamp`  | `#b8322a` | `#f08074` | rubber stamp red: expiring, overdue, destructive            |

- **Type**: Schibsted Grotesk (variable, self-hosted) for everything, with tabular lining figures (`.figures`)
  for amounts and dates. Spline Sans Mono only for raw OCR text, which is printed text.
- **The one ornament** is the library index card (`.index-card`: red header rule, blue ruled lines, text sitting
  on the lines). It appears where the app introduces itself: sign-in and empty states. Everything else is plain.
- **Layout**: left-aligned. Desktop: the sidebar on the board, the page as a sheet of paper. Phone: top bar,
  bottom bar with Inbox, Documents, Items, Warranties.
- **Motion**: none by default; motion only answers an action, and `prefers-reduced-motion` turns it off.
- **Copy**: sentence case, plain verbs, the user's words (receipt, warranty, item), never the system's.

## Structure

| Path                       | What                                                                      |
| -------------------------- | ------------------------------------------------------------------------- |
| `src/styles/main.css`      | tokens (`@theme`), dark mode, base styles, the index card                 |
| `src/layouts/AppShell.vue` | sidebar, phone bars, the page sheet                                       |
| `src/lib/navigation.ts`    | the sections, their icons and order                                       |
| `src/api/`                 | the OpenAPI contract, generated types, typed client, query hooks          |
| `src/components/`          | shared components; `ui/` for the shadcn-style primitives                  |
| `src/pages/`               | one file per page                                                         |
| `public/theme-init.js`     | applies the theme before the first paint (CSP-friendly, no inline script) |

The theme follows the system until the user picks one (stored in `localStorage` as `ownledger.theme`).
