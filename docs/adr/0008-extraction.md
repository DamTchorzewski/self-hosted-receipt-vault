# Details of documents: rules first, an optional local LLM, a person confirms

Status: accepted
Date: 2026-12-15

## Context

Once a document's text is read (ADR 0007), the useful parts have to come out of it: the shop, tax id, number,
date, total, currency, VAT, the item, its serial number and warranty, and the bought lines. Receipts are mostly
Polish (thermal paper, OCR errors, `SUMA PLN`, `NIP`, `PTU`), invoices are Polish or English. OwnLedger runs on a
home server, often without a GPU, and must work fully with no AI at all; nothing may leave the server unless the
owner points it at their own model. A wrong total silently stored is worse than no total.

## Decision

- **Rules first**, always: `ReceiptRules` reads every field from the text with regular expressions and checks
  (the NIP checksum, OCR digit fixes such as `O` → `0`, VAT that must fit the rates and the total, lines that
  should add up to the total). Each field is a `Finding`: the value, a confidence (High / Check / Low), its
  source (rules, local AI, memory of corrections, the user) and a reason in plain words.
- **An optional local LLM** through Spring AI 2.1 (`spring-ai-ollama` and `spring-ai-client-chat` without the
  starter, so nothing is configured unless `OLLAMA_URL` is set). Ollama is called with a JSON schema made from
  the answer record (`format`), temperature 0 and thinking off; photos and OCR'd scans also send the first page
  as a JPEG to a vision model. The default model is `qwen3-vl:4b`: a small model that reads Polish and sees the
  picture. A model that does not answer, times out or returns nonsense leaves the rules' answer with a
  note; the job does not retry for the model's sake.
- **The merge** (`Merger`) goes field by field: the same value from both is High; a value only the model found is
  Check; when they differ, names (shop, item) follow the model and numbers follow the rules, both marked Check
  with what the other one read. Lines from the model replace the rules' lines only when those were not High.
- **People decide**: nothing is final until a member confirms or corrects it on the document page; the inbox
  lists what waits for review. Confirming publishes `ExtractionConfirmed` (with the details as typed values)
  for the items and warranties modules.
- **Corrections are remembered** per space (`extraction_correction`): a shop renamed once is named so on the next
  document with the same tax id or the same printed name (source "memory", High), and the latest corrections go
  to the model as examples.
- **Jobs**: db-scheduler task `extract-document`, started by `DocumentRead` after the commit
  (`@ApplicationModuleListener`), three attempts; confirmed details are kept when a document's text is read
  again, unless a member asks to read the details again.
- **Status**: `system.api.Capability` lets modules report optional parts; the header shows OCR and the local AI
  (on, off, or a problem such as a model not pulled) from `/api/system/info`.

## Consequences

- With no model at all the rules read most fields of ordinary receipts and invoices; the accuracy on documents
  they were not written against is measured and published (docs/extraction.md), not guessed.
- A vision model needs RAM and patience without a GPU. The work runs in the background, and the review shows
  the details once both the rules and the model are done.
- The fields stored are text with their source and reason (JSON in `extraction.fields`), plus typed summary
  columns (shop, date, total, currency) for lists and later modules.
- Word positions (to mark the read lines on the scan, as DESIGN.md asks) are not taken from Tesseract yet.
