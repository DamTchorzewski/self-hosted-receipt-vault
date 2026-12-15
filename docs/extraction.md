# Extraction

How OwnLedger reads the details of a document, how well, and how to add a local model. The decision behind it:
[ADR 0008](adr/0008-extraction.md).

## What is read

Shop, tax id (Polish NIP with its checksum, EU VAT ids), document number, date, total, currency, VAT, the item,
its serial number, the warranty in months, and the bought lines (name, quantity, unit price, amount). Every field
says how sure it is:

| Confidence | Means                                                                  |
| ---------- | ---------------------------------------------------------------------- |
| High       | checked: a valid checksum, the rules and the model agree, or confirmed |
| Check      | probably right; look before confirming (one reader only, or a clash)   |
| Low        | found but does not fit (VAT that does not match the total), or missing |

Hover or focus the badge to read why. Nothing is final until someone confirms it on the document page.

## How well: the rules alone

`ExtractionAccuracyTest` runs the rules over made-up receipt texts (`backend/src/test/resources`). A field is right
when it equals the expected value exactly (amounts to the grosz, names letter for letter, an expected "none" must
stay empty). The numbers below come from the rules alone, with no model.

**Holdout set**: 8 documents (Polish and English receipts, invoices and a warranty card) written after the rules
and never tuned against. This is the number to expect on new documents of the same kinds.

| Field          | Right   | Accuracy |
| -------------- | ------- | -------- |
| vendor         | 5 / 8   | 63 %     |
| taxId          | 7 / 8   | 88 %     |
| number         | 7 / 8   | 88 %     |
| date           | 6 / 8   | 75 %     |
| total          | 7 / 8   | 88 %     |
| currency       | 7 / 8   | 88 %     |
| vat            | 7 / 8   | 88 %     |
| warrantyMonths | 8 / 8   | 100 %    |
| product        | 7 / 8   | 88 %     |
| serialNumber   | 8 / 8   | 100 %    |
| lines          | 8 / 8   | 100 %    |
| **all fields** | 77 / 88 | 87,5 %   |

What it missed, left as found so the number stays honest:

- the shop: a mall's name printed above the shop's, the buyer's name on the same line in a two-column invoice,
  and a warranty card headed "PRODUCT GUARANTEE";
- a date of sale next to a later date of issue, a tax id and a date mangled by OCR (`O` for `0` inside dates);
- German `MwSt` VAT; a fuel receipt whose total is labelled `Kwota:`; a product name cut before "6pc".

**Design set**: 20 documents the rules were written against. It only guards against regressions: 100 % here
says nothing about new documents.

| Field          | Right     | Accuracy |
| -------------- | --------- | -------- |
| vendor         | 20 / 20   | 100 %    |
| taxId          | 20 / 20   | 100 %    |
| number         | 20 / 20   | 100 %    |
| date           | 20 / 20   | 100 %    |
| total          | 20 / 20   | 100 %    |
| currency       | 20 / 20   | 100 %    |
| vat            | 20 / 20   | 100 %    |
| warrantyMonths | 20 / 20   | 100 %    |
| product        | 20 / 20   | 100 %    |
| serialNumber   | 20 / 20   | 100 %    |
| lines          | 20 / 20   | 100 %    |
| **all fields** | 220 / 220 | 100,0 %  |

The tables are rewritten on every test run to `backend/build/reports/`. A field that drops below its threshold
fails the build.

## A local model

The rules work without any model. A local model in Ollama reads the same text (and the picture of photos and
scans) and fills what the rules missed; fields both read alike become High.

```sh
docker compose --profile ai up -d
docker compose exec ollama ollama pull qwen3-vl:4b
# in .env
OLLAMA_URL=http://ollama:11434
docker compose up -d
```

| Model          | Notes                                                 |
| -------------- | ----------------------------------------------------- |
| `qwen3-vl:4b`  | the default; reads text and pictures, Polish included |
| `qwen2.5vl:3b` | an older, smaller vision model                        |
| `qwen3:4b`     | text only: set `OWNLEDGER_AI_IMAGES=false`            |

- Without a GPU a page can take minutes; it runs in the background and `OWNLEDGER_AI_TIMEOUT` caps it. Timings
  on real hardware are not measured yet. The model's accuracy depends on the model and the hardware, so it is not part
  of the tables above; `ExtractionIT` tests how its answer is merged, with a fake Ollama.
- The header shows whether Ollama answers and whether the model is pulled.
- Nothing is sent anywhere but the `OLLAMA_URL` you set.

## Corrections

What you change when confirming is kept for the space: a shop renamed once is named so on its next receipt (by
its tax id or the same printed name), and the latest corrections are shown to the model as examples.
