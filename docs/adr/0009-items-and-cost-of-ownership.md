# Items and what they really cost

Status: accepted
Date: 2026-12-15

## Context

The plan's second killer feature: an item (a car, a bike, a laptop) collects its purchase and everything spent on
it later, and the app says what owning it costs per month and per year and what it is still worth. The numbers
must be explainable by hand, stay correct with money (no floating-point cents), and work with one or many
currencies in a space without inventing exchange rates.

## Decision

- **Model**: `item` (name, kind, purchase date, price, currency, serial number, the receipt, the depreciation
  method, an optional sale) and `item_expense` (date, kind, amount, description, an optional document). Both
  carry `space_id`, every query takes the space (ADR 0006). A deleted document leaves the item and its
  expenses (`ON DELETE SET NULL`). Expenses use the item's currency; a space's totals add only the items in
  the space's currency and say how many were left out.
- **Kinds of expense**: upgrades (they add to what the item is), and care and running costs (service, parts,
  insurance, energy, other). The waterfall on the item page is purchase + upgrades + care = paid in all.
- **Depreciation**, editable per item: none; straight-line (`(price − residual) × months / life`, down to the
  residual value); declining balance (`price × (1 − rate)^(months / 12)`, never below the residual). Months
  are whole calendar months plus the share of the month begun, so a value moves day by day.
- **Cost of owning** = paid in all − value today (or the sale price once sold), divided by the months owned
  (at least one) for the cost per month, × 12 for the year. The calculation (`Ownership`) is a pure function
  in `BigDecimal` (`DECIMAL64`, cents rounded half-even) and is unit-tested with worked examples.
- **From a receipt**: a confirmed extraction offers "Add as an item", which opens the form filled with the
  product (or the only line), price, date, currency, serial number and the document. A person checks it; no
  item is made behind their back from an `ExtractionConfirmed` event.
- **Charts**: Apache ECharts through `vue-echarts`, only the bar and line charts, drawn as SVG and coloured
  from the design tokens of the current theme; each chart has its figures as text for screen readers.

## Consequences

- Values are estimates and say so; the owner can change the method, life, rate or residual at any time and
  every figure follows.
- No exchange rates in v1.0: a space with items in several currencies sees totals for its own currency only.
- The vue-echarts element is styled outside Tailwind's layers, so a chart's height sits on a wrapper element.
