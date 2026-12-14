# Status

What works, what is next and what waits for the owner, as of **2026-12-14**. The plan is in [plan.md](plan.md).

## Milestones

| #   | Milestone                    | State       |
| --- | ---------------------------- | ----------- |
| M0  | bootstrap                    | in review   |
| M1  | spaces and authentication    | not started |
| M2  | documents                    | not started |
| M3  | extraction                   | not started |
| M4  | items and TCO                | not started |
| M5  | warranties and notifications | not started |
| M6  | exports and semantic search  | not started |
| M7  | launch                       | not started |

## Works (M0)

- Gradle build (Java 25, Spring Boot 4.2, Spring Modulith 2.2) with Error Prone + NullAway, Spotless, dependency
  locking; module boundaries verified by Spring Modulith and ArchUnit.
- API skeleton: `/api/system/info`, Actuator health, OpenAPI contract with a test that keeps the committed copy
  in sync, `ProblemDetail` errors, Flyway with the Modulith event registry.
- Web app shell (Vue 3, Tailwind 4, PWA manifest): sidebar and phone navigation, light and dark theme, empty
  states for every section; e2e and axe checks on desktop and mobile.
- `docker compose up -d` starts app, PostgreSQL 18 + pgvector and Apprise from empty volumes with a generated
  database password; proved by `pnpm test:stack` (CI on `main` and `develop`).
- CI (`ci.yml`), image build and compose smoke (`build.yml`), release to GHCR (`release.yml`), community files.

## Waits for the owner

- GitHub settings listed in [repository.md](repository.md) (rulesets, security features, labels, Discussions).
