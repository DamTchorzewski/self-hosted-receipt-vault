# OwnLedger design

The visual direction of OwnLedger, written on 2026-12-15 from the owner's concept (`.scratch/design/concept.jpg`, local
only). The concept is the target: a warm, dark "ledger room" in titanium and bronze, calm and precise, where a scanned
receipt turns into clean fields and every item shows what it really costs. Bring every screen (overview, documents,
review, items, warranties, TCO, notifications, spaces, settings, sign-in, mobile capture) to this level.

## What to take from the concept

- **Sidebar + command search** (`⌘K`) across assets, receipts and warranties; system status (OCR, local AI online/off)
  in the header; one primary action "Scan receipt / Add item".
- **KPI row**: total asset value, active warranties, upcoming expirations (highlighted in bronze when > 0), projected
  annual TCO.
- **Receipt review**: the scan with detection corners and highlighted lines on the left; extracted fields as tiles
  (vendor, date, amount, item, warranty) with a confidence indicator per field; accept / edit.
- **TCO & depreciation**: a waterfall (purchase + upgrades + care = TCO) and a depreciation curve with the current value.
- **Tables** with sparklines, a warranty countdown list with progress bars and days left, connected documents as chips.

## What not to copy

- Real brands in demo data (Apple, Sony): sample data uses fictional shops and products.
- Odd words in the image ("Tepair", "Adds All", "Warm solar titanium-bronze" as a subtitle): all copy is real, plain
  language, PL and EN.
- "Confidence 99.4 %" without meaning: confidence is per field, shown as High / Check / Low with the reason on hover.

## Overview layout (built 2026-12-16)

- KPI row first; then two panels side by side from `xl`: **Last receipt read** (the newest ready document as a scan
  with corner marks, its fields as tiles and the lowest confidence as a badge) and **Cost of owning** (the item with
  the highest yearly cost, as the waterfall and the value curve).
- Then **Your items** (six rows with price, cost a year and a sparkline; columns drop away on narrow screens) beside
  **Ending next** (countdown cards), and **Added lately** at the bottom.
- On a phone everything stacks in the same order; the item table keeps only name and price.

## Palette: "Titanium Bronze"

Unique to OwnLedger: warm charcoal with bronze-amber, cool steel for neutral data. Tokens as CSS custom properties in
OKLCH (convert and check: text ≥ 4.5:1, UI ≥ 3:1, both themes). The bright yellow of the concept's button becomes bronze
gold, so OwnLedger never looks like SaveVault's lime.

| Token              | Dark      | Light     | Use                                                |
| ------------------ | --------- | --------- | -------------------------------------------------- |
| `--bg`             | `#0F0E0C` | `#F7F5F1` | page                                               |
| `--surface`        | `#171512` | `#FFFFFF` | panels                                             |
| `--surface-raised` | `#1F1C18` | `#EFEBE4` | cards, selected row                                |
| `--border`         | `#2E2A24` | `#DDD6CB` | hairlines, the faint grid on KPI cards             |
| `--text`           | `#F1ECE4` | `#1A1712` | body                                               |
| `--text-muted`     | `#A89F92` | `#5E564B` | labels                                             |
| `--primary`        | `#E9A83A` | `#9A5B07` | primary action, highlights, focus                  |
| `--on-primary`     | `#1A1205` | `#FFFFFF` | text on primary                                    |
| `--steel`          | `#8FA3B8` | `#46596D` | neutral data series, links                         |
| `--success`        | `#5BC98B` | `#1D7A4A` | warranty active, AI online                         |
| `--warning`        | `#F0B44C` | `#9A5B07` | expiring ≤ 30 days (with an icon, not colour only) |
| `--danger`         | `#EF6A5B` | `#B3261E` | expired, failed extraction                         |

Chart series: steel, bronze, sage `#9DB59A`, clay `#C98B6B`, slate `#6E7F99`.

## Type, space, shape

- **Manrope** (UI) with **IBM Plex Mono** for amounts, ids and serial numbers, self-hosted; money in tabular figures.
- 4 px grid; radius 8 / 14; KPI cards with a faint 24 px grid texture and a 1 px border; no heavy shadows.
- Motion: 150–220 ms; the scan frame animates once when extraction finishes; `prefers-reduced-motion` respected.

## Libraries

Vue 3 + **shadcn-vue** (reka-ui) + **Tailwind CSS 4** with these tokens; **Lucide** icons; **TanStack Query** and
**TanStack Table** (vue) for data and tables; **vue-echarts** (Apache ECharts) for waterfall, depreciation and
sparklines with a theme from these tokens; **motion-v** for motion; a command palette on reka-ui; camera capture in the
PWA with edge detection (jscanify / OpenCV.js in a worker) and a review screen designed for phones.

## Screens to bring to this level

Sign-in and first run, Overview (concept), Documents (grid/list, filters, drop zone), Receipt review (concept),
Items and item detail with TCO, Warranties (calendar + countdown), Notifications rules, Spaces and members, Settings,
mobile capture flow; empty states; light theme of equal quality.
