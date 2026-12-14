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
- **Space isolation**: `SpaceIsolationIT` reads `/v3/api-docs` and, for every operation under
  `/api/spaces/{spaceId}`, proves that a member of another space gets the same 404 as for a missing space, that
  each role below the endpoint's `x-space-role` gets 403 and each role at or above it gets past the check, and
  that nobody signed in gets in. A new endpoint is covered without writing a test. Fixtures are written with SQL
  and sign in with API tokens (`SpaceFixtures`), so the hundred-odd cases run in seconds.
- **Sign-in flows**: `AuthIT` drives the browser's way in with a cookie jar: first account, XSRF, password,
  invitations, API tokens.
- **e2e** answers every API call with a small fake API (`mockApi` in `helpers.ts`: signed in as Ada or not), fails on any console error, checks
  that no page scrolls sideways, and runs axe in light and dark.
- No real network calls, clocks or random values in assertions; a fixed `Clock` bean in tests that need time.
