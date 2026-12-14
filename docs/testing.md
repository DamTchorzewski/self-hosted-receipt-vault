# Testing

How the tests are organised and run. The rules behind them are in `standards/testing.md` and `standards/java.md`.

| Command           | Runs                                                                | Needs                                  | Where                                      |
| ----------------- | ------------------------------------------------------------------- | -------------------------------------- | ------------------------------------------ |
| `pnpm test`       | JUnit unit tests, Spring Modulith and ArchUnit rules, Vitest        | nothing                                | `backend/src/test`, `web/src/**/*.test.ts` |
| `pnpm test:it`    | Spring Boot against PostgreSQL 18 + pgvector (Testcontainers)       | Docker                                 | `backend/src/integrationTest`              |
| `pnpm test:e2e`   | the built web app in Chromium, desktop and Pixel 7, axe WCAG 2.2 AA | nothing                                | `web/tests/e2e`                            |
| `pnpm test:stack` | `docker compose up` from empty volumes, health, API and web app     | Docker, the image (`pnpm build:image`) | `scripts/stack-smoke.mjs`                  |

## Rules

- **Unit tests** cover logic without Spring or I/O: parsers, calculations, the extraction rules.
- **Integration tests** (`*IT`) start the application on a random port against a real database. One container
  is shared per test run (`TestcontainersConfiguration`).
- **Contract**: `OpenApiContractIT` fails when `web/src/api/openapi.json` differs from the running API; run
  `pnpm api:contract` and commit the result with the change.
- **Space isolation** (from M1): every endpoint that reads space data has a test proving a member of another
  space gets 404, for each role.
- **e2e** answers every API call with fixtures (`mockApi` in `helpers.ts`), fails on any console error, checks
  that no page scrolls sideways, and runs axe in light and dark.
- No real network calls, clocks or random values in assertions; a fixed `Clock` bean in tests that need time.
