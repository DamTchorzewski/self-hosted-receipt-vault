# Testing

How the tests are organised and run. The rules behind them are in `standards/testing.md` and `standards/java.md`.

| Command           | Runs                                                                | Needs                                  | Where                                      |
| ----------------- | ------------------------------------------------------------------- | -------------------------------------- | ------------------------------------------ |
| `pnpm test`       | JUnit unit tests, Spring Modulith and ArchUnit rules, Vitest        | nothing                                | `backend/src/test`, `web/src/**/*.test.ts` |
| `pnpm test:it`    | Spring Boot against PostgreSQL 18 + pgvector (Testcontainers)       | Docker; `tesseract` for the OCR cases  | `backend/src/integrationTest`              |
| `pnpm test:e2e`   | the built web app in Chromium, desktop and Pixel 7, axe WCAG 2.2 AA | nothing                                | `web/tests/e2e`                            |
| `pnpm test:stack` | `docker compose up` from empty volumes, OCR, backup and restore     | Docker, the image (`pnpm build:image`) | `scripts/stack-smoke.mjs`                  |

## Rules

- **Unit tests** cover logic without Spring or I/O: parsers, calculations, the extraction rules.
- **Integration tests** (`*IT`) start the application on a random port against a real database. One container
  is shared per test run (`TestcontainersConfiguration`).
- **Contract**: `OpenApiContractIT` fails when `web/src/api/openapi.json` differs from the running API; run
  `pnpm api:contract` and commit the result with the change.
- **Space isolation**: `SpaceIsolationIT` reads `/v3/api-docs` and, for every operation under
  `/api/spaces/{spaceId}`, proves that a member of another space gets the same 404 as for a missing space, that
  each role below the endpoint's `x-space-role` gets 403 and each role at or above it gets past the check, and
  that nobody signed in gets in. A new endpoint is covered without writing a test. Fixtures are written with SQL
  and sign in with API tokens (`SpaceFixtures`), so the hundred-odd cases run in seconds.
- **Sign-in flows**: `AuthIT` drives the browser's way in with a cookie jar: first account, XSRF, password,
  invitations, API tokens.
- **Documents**: `DocumentsIT` uploads the files in `integrationTest/resources/fixtures` (an English invoice
  with a text layer, a Polish receipt photo, a scanned Polish warranty card; all made up) and waits for the
  reading job. Without `tesseract` (5.x, `pol` and `eng`) on the `PATH` the OCR cases are skipped, unless
  `OWNLEDGER_REQUIRE_OCR=true`, as in CI. `S3BlobStoreIT` runs the S3 store against S3Mock.
- **Security**: `SecurityIT` checks the headers on API, page and Swagger responses and that sign-in slows down
  after the allowed tries; `SecurityHeadersTest` keeps the policy of `vite preview` (which the e2e tests run
  under) equal to the server's, so a page that breaks the policy fails e2e.
- **Polish search and filing**: `LemmasTest` and `LemmaSearchIT` (words in any form, the start-up pass over older
  documents); `KindsTest` files the 20 texts of the extraction set by their kind.
- **Stack**: `scripts/stack-smoke.mjs` starts the image from empty volumes, signs up, reads a receipt with OCR,
  backs up with `scripts/backup.sh`, deletes the receipt, restores with `scripts/restore.sh` and checks the file
  comes back byte for byte.
- **Extraction accuracy**: `ExtractionAccuracyTest` runs the rules over made-up receipt texts in
  `test/resources/extraction` (the set the rules were written against, a regression guard) and
  `extraction-holdout` (never tuned against: the honest number), and writes both tables to
  `backend/build/reports/`. A field below its threshold fails the build. Results: [extraction.md](extraction.md).
- **Extraction end to end**: `ExtractionIT` uploads PDFs and answers the model's calls with a small fake Ollama
  (`/api/tags`, `/api/chat`), so the merge of rules and AI, the corrections remembered for the next document and
  a model that does not answer are tested without a GPU.
- **e2e** answers every API call with a small fake API (`mockApi` in `helpers.ts`: signed in as Ada or not), fails on any console error, checks
  that no page scrolls sideways, and runs axe in light and dark.
- No real network calls, clocks or random values in assertions; a fixed `Clock` bean in tests that need time.
