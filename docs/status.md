# Status

What works, what is next and what waits for the owner, as of **2026-12-15**. The plan is in [plan.md](plan.md).

## Milestones

| #   | Milestone                    | State       |
| --- | ---------------------------- | ----------- |
| M0  | bootstrap                    | done        |
| M1  | spaces and authentication    | done        |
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

## Works (M1)

- Accounts with Argon2id passwords: the first one administers the instance, later ones join with an invitation
  link (or freely with `OWNLEDGER_SIGNUP=open`); optional single sign-on through any OIDC provider.
- Browser sessions in an `HttpOnly` cookie kept in PostgreSQL (idle and hard expiry), CSRF double-submit;
  personal API tokens for scripts.
- Spaces with Owner, Editor and Viewer; members, roles, invitation links, leaving and deleting a space.
- Tenant isolation proven for every space endpoint and every role (`SpaceIsolationIT`), and by an ArchUnit rule
  on the repositories ([ADR 0006](adr/0006-sessions-spaces-and-roles.md)).
- Web app: sign-in, sign-up and invitation pages, a space switch, settings for the account,
  the space, its members and invitations, and API tokens.

## Works (design system)

- The "Titanium Bronze" direction of [DESIGN.md](../DESIGN.md) across the app: OKLCH tokens in light and dark
  with checked contrast, Manrope and IBM Plex Mono, the scan frame, an overview with the four figures, a
  command palette, and a page for when the server does not answer.

## Waits for the owner

- GitHub settings listed in [repository.md](repository.md) (rulesets, security features, labels, Discussions).
