# Claim and sale exports, and search by meaning

Status: accepted
Date: 2026-12-15

## Context

Two killer features of the plan close M6. A warranty claim or a sale needs the proof of purchase, the serial
number, the warranty terms and the care an item had, in one file a shop or a buyer can open. And a person
remembers "the drill I bought last spring", not the words printed on its invoice; the full-text search of ADR 0007
cannot find that.

## Decision

- **Exports** (`exports` module): `GET /api/spaces/{space}/exports/items.zip?item=…&purpose=CLAIM|SALE` (and
  `items.pdf` for the summary alone), for any member, up to 50 items. The ZIP holds `summary.pdf` and every
  document the items name (receipt, warranty terms, expense documents) once, as uploaded, under
  `documents/NN-name`. The PDF is made with OpenPDF and embeds Liberation Sans, so Polish letters print; a claim
  shows purchase, serial number and where each warranty stands on the day, a sale adds what was paid in all, the
  care and the value today. The module reads the other modules only through their `api` packages
  (`ItemRecords`, `ItemCoverages`, `DocumentContents.original`). The response is written on the request's own
  thread: an async body would be dispatched again without the caller's bearer authentication. Snapshot tests
  compare the PDF's text with `src/test/resources/exports/*.txt`.
- **Search by meaning** (`search` module): one embedding per document in `document_embedding` (pgvector, no fixed
  size because it depends on the model), made by an embedding model on the same Ollama through Spring AI
  (`embeddinggemma` by default: multilingual, small enough for a CPU). What is embedded: the title, the confirmed
  shop, product and lines, "Bought in April 2026", then the text. A document read or confirmed is marked as
  waiting; a db-scheduler job embeds what waits, a few at a time, five attempts each. Rows of another model are
  never compared and are embedded again.
- **Time words**: `TimePhrases` takes English and Polish phrases out of the query ("last spring", "zeszłej wiosny",
  "w marcu 2025", "in 2024", "last year", "wiosną") and turns them into a date range on the purchase date (or the
  upload date). Embeddings cannot know what "last spring" means on a given day; a pure, unit-tested parser can.
- Search returns at most 20 documents with a cosine similarity of at least 0.25, scoped to the space like every
  query (ADR 0006). Without `OLLAMA_URL` it answers `available: false` and the web app says so.

## Consequences

- The vector column has no index: an exact scan of one space's rows is fast up to tens of thousands of documents,
  which is far more than a household has. An HNSW index needs a fixed size and is left for when it matters.
- Search by meaning needs the local model; full-text search stays the default and needs nothing.
- The relevance of a real model is not measured in CI (no model there); `SemanticSearchIT` proves the pipeline
  with a fake model whose vectors are bags of concepts.

## Alternatives

- **Hybrid ranking in one list** (full text + vectors): two modes are easier to explain, and a word search already
  marks the matched words.
- **Embeddings in the extraction LLM's prompt** or a cloud embedding API: against the privacy promise.
- **Jasper or iText for the PDF**: heavier, or AGPL.
