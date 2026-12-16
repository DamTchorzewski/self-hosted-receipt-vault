# Contributing to OwnLedger

Thank you for helping. This page is the short version; the details are in [docs/](../docs/).

## Set up

Requirements: JDK 25 (Gradle downloads it if missing), Node 22 (`.nvmrc`), pnpm 11, Docker.

```bash
pnpm install
pnpm dev:api    # the API on :8080; starts PostgreSQL and Apprise from compose.dev.yaml
pnpm dev:web    # the web app on :5173, forwarding /api to :8080
```

## Checks

Run before you open a pull request; CI runs the same:

| Command         | What                                                                |
| --------------- | ------------------------------------------------------------------- |
| `pnpm check`    | formatting, Error Prone + NullAway, ESLint, types, unit tests       |
| `pnpm test:it`  | integration tests against real PostgreSQL (needs Docker)            |
| `pnpm test:e2e` | the web app in Chromium, desktop and mobile, with axe (WCAG 2.2 AA) |
| `pnpm format`   | fixes the formatting (Spotless, Prettier)                           |

An API change also updates the contract: `pnpm api:contract`, and commit `web/src/api/`.

## Branches and commits

- Branch from `develop`: `<type>/<topic>`, e.g. `fix/receipt-date-parsing`. Pull requests go into `develop`.
- Commits follow [Conventional Commits](https://www.conventionalcommits.org) in English (`feat(items): add fuel
expenses`); a hook checks them.
- One topic per pull request; a bug fix comes with the test that would have caught it.
- Architecture decisions are recorded in [docs/adr/](../docs/adr/); propose a new record for a structural change.

Look for issues labelled `good first issue`. Questions go to
[Discussions](https://github.com/DamTchorzewski/self-hosted-receipt-vault/discussions).
