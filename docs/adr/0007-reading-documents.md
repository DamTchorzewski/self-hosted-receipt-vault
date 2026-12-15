# Reading documents: PDFBox, the Tesseract command, db-scheduler and PostgreSQL search

Status: accepted
Date: 2026-12-15

## Context

A document arrives as a PDF with a text layer, a scanned PDF or a phone photo of a receipt, mostly in Polish
or English. Its text has to become searchable within seconds, on a small home server (a Raspberry Pi 5 or a
NAS), without a broker or a second service, and a failed read must not lose the file. The same space must
never hold the same file twice. Search has to find Polish words typed without diacritics ("pila" for "Piła").

## Decision

- **File type from the bytes**: `tika-core` only (no Tika parser modules, which bring dozens of libraries).
  Accepted: PDF, JPEG, PNG, TIFF, WebP; anything else is a 415 before anything is stored.
- **PDF**: PDFBox 3 reads the text layer page by page. A page with fewer than 16 visible characters counts as
  scanned and is rendered at 300 DPI in grey for OCR, up to `OWNLEDGER_OCR_MAX_PAGES` pages.
- **Images**: ImageIO with TwelveMonkeys (JPEG in CMYK, WebP); metadata-extractor turns a photo upright from
  its EXIF orientation before OCR and the thumbnail.
- **OCR**: the `tesseract` command (5.x, `pol+eng`) in a child process with `OMP_THREAD_LIMIT=1` and a time
  limit, not Tess4J: a crash or a runaway page cannot take the JVM with it, and the image only needs the
  Debian packages. OCR can be switched off (`OWNLEDGER_OCR=false`); the document is then kept with no text.
- **Jobs**: db-scheduler on the PostgreSQL table `scheduled_tasks`. The upload stores the file, inserts the
  row and schedules the task in one transaction, so a restart never loses a document waiting to be read.
  Four attempts with exponential backoff from 30 s; after the last one the document is `FAILED` with a reason
  and can be read again by hand. `OWNLEDGER_READING_THREADS` bounds the CPU used.
- **Storage keys** per document (`spaces/{space}/documents/{document}/original`, `…/thumbnail.jpg`), not per
  hash: deleting one document can never remove a file another one still points at. The same file twice in
  one space is refused by a unique index on `(space_id, sha256)` with a 409 that names the document there.
  Files are removed after the commit by listeners of `DocumentDeleted` and `SpaceDeleted`.
- **Search**: a generated `tsvector` column with a GIN index. PostgreSQL ships no Polish dictionary, so
  Polish text goes through the `simple` configuration over `unaccent` (an immutable wrapper), and English
  words are stemmed as well. Title and tags weigh most. A query matches word prefixes without accents or the
  English stems (`websearch_to_tsquery`); fragments are marked with `ts_headline` between private-use
  characters that the web app turns into `<mark>` elements, never HTML.
- The module publishes `DocumentRead` when the text is stored, for the extraction in M3.

## Consequences

- One container still does everything; the image grows by about 30 MB for Tesseract and its two languages.
- Polish words are matched by prefix: "pił" finds "piła" and "piłę".
- Update 2026-12-15: Polish words are also matched by lemma. PostgreSQL still has no Polish dictionary, so the
  app keeps the dictionary forms of each document's words (Morfologik's Polish dictionary, BSD-licensed, used by
  LanguageTool and Lucene) in a `lemmas` column that feeds the same `tsvector`, and a query word matches its own
  forms too: "piłę" finds "piły", "łańcuchem" finds "łańcuchy". Words under three letters keep their form (they are
  mostly abbreviations). The API did not change.
- OCR quality depends on the photo; the user can always read the original and correct the title and tags.
- CI installs Tesseract for the integration tests and fails when it is missing (`OWNLEDGER_REQUIRE_OCR`);
  locally the OCR cases are skipped without it.
