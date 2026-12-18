# Front end

The web app in `web/`: Vue 3, TypeScript, Vite, Tailwind CSS 4, TanStack Query, Vue Router, vite-plugin-pwa.
Why Vue: [ADR 0004](adr/0004-vue-front-end.md).

## Design direction: Titanium Bronze

The direction is [DESIGN.md](../DESIGN.md): a warm, calm "ledger room" in charcoal and bronze, with cool steel for
neutral data. This section records how it is built.

- **Tokens** live in `src/styles/main.css` as OKLCH custom properties (`--color-bg`, `surface`, `raised`, `border`,
  `border-strong`, `text`, `muted`, `primary`, `primary-wash`, `on-primary`, `steel`, `success`, `warning`,
  `danger`, `danger-wash`, `series-1…5`). Light is the base, and `.dark` on `<html>` switches every token.
- **Contrast**, checked with the WCAG formula on the hex values from DESIGN.md:

| Pair                                  | Dark      | Light                                                      |
| ------------------------------------- | --------- | ---------------------------------------------------------- |
| `text` on `bg` / `surface`            | 16.4      | 16.4 / 17.9                                                |
| `muted` on `bg` / `raised`            | 7.4 / 6.5 | 6.6 / 6.1                                                  |
| `primary` on `bg` / `raised`          | 9.3 / 8.2 | 5.0 / 4.6                                                  |
| `on-primary` on `primary` (button)    | 8.9       | 5.4                                                        |
| `success` on `raised`                 | 8.2       | 5.5 (darkened from DESIGN.md's `#1D7A4A`, which gave 4.49) |
| `danger` on `surface`                 | 6.0       | 6.5                                                        |
| `border-strong` (inputs) on `surface` | 3.2       | 3.9                                                        |

`border` is a decorative hairline (1.3:1). Every form control uses `border-strong` (≥ 3:1, WCAG 1.4.11).
axe runs on every page in both themes (`a11y.spec.ts`).

- **Type**: Manrope (variable) for the interface, IBM Plex Mono for versions, ids and secrets; amounts use tabular
  figures (`.figures`). Both fonts are self-hosted through Fontsource.
- **The one ornament** is the **scan frame** (`.scan-frame`): four bronze corner brackets, the frame a scanner
  draws around a detected receipt. It surrounds the sign-in card, empty states and, from M3, the receipt under
  review. KPI cards carry a faint 24 px grid (`.grid-texture`).
- **Shape**: radius 8 px for controls and 14 px for panels, 1 px borders, no shadows.
- **Layout**, after the desktop concept: a header with the wordmark and the build tag
  ("[Self-Hosted v1.0.0 • Docker]", Docker only when true), a wide centred search that opens the command palette
  (`⌘K` / `Ctrl K`), one system status ("Active (Local AI online)", the parts in a popover), the one primary
  action ("Scan receipt") and the avatar menu (space, settings, theme, sign out); a sidebar card of sections with
  counts. The overview has no visible title: compact figures with an "i" for the long note, the receipt analysis
  panel, the TCO and depreciation matrix, the Assets table and the warranty countdown.
- **The scanner's lime** (`--color-scan`, `--color-scan-mark`) marks only scanning: the phone's scan button, the
  scan page's corner marks and scan line, and the receipt preview on the overview.
- **Phone layout** (below 1024 px) is its own, after the phone concept, not the desktop squeezed: a compact
  header (name, version, one status line, search, the avatar that opens the account sheet with the space,
  inbox, search, system, settings, theme and sign out), the tab bar Overview / Items / Documents / Warranties,
  and a floating lime "Scan receipt" button that opens `/scan`: the back camera full screen (`getUserMedia`,
  the torch where the device has one, the system camera as the fallback), the photo straightened full screen,
  read under a "Scanning receipt…" pill, then a sheet with what was read and "Save to vault". The overview shows
  the figures as 2 × 2 tiles, the warranty countdown and where reminders go; an item opens without the app
  header (back, name, share, actions) with its warranty progress, a segmented cost bar, the depreciation curve,
  its connected documents and reminders; a document keeps "Confirm details" above the tab bar.
- **Copy**: sentence case, plain verbs, no all-caps labels; demo data uses fictional shops and products.
- **Motion**: 150–220 ms, only in answer to an action; `prefers-reduced-motion` turns it off.
- **Libraries** of DESIGN.md join with the first screen that needs them, so no unused code ships: vue-echarts
  (TCO waterfall, depreciation, sparklines) and TanStack Table in M4, motion-v with the receipt review in M3.

## Structure

| Path                       | What                                                                      |
| -------------------------- | ------------------------------------------------------------------------- |
| `src/styles/main.css`      | tokens (`@theme`), dark mode, base styles, scan frame, grid texture       |
| `src/layouts/AppShell.vue` | sidebar, phone bars, the page sheet                                       |
| `src/lib/navigation.ts`    | the sections, their icons and order                                       |
| `src/api/`                 | the OpenAPI contract, generated types, typed client, query hooks          |
| `src/components/`          | shared components; `ui/` for the shadcn-style primitives                  |
| `src/pages/`               | one file per page                                                         |
| `public/theme-init.js`     | applies the theme before the first paint (CSP-friendly, no inline script) |

The theme follows the system until the user picks one (stored in `localStorage` as `ownledger.theme`).
