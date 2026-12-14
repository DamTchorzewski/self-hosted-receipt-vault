# Generate the database password on the first start instead of shipping a default

Status: accepted
Date: 2026-12-14

## Context

`docker compose up -d` must work on a clean machine with no `.env`. PostgreSQL refuses to start without a
password, and a default password in the compose file would be the same on every install (the standards forbid
values in `.env.example` and the source).

## Decision

- A one-shot `init` service (the PostgreSQL image, no extra download) writes `postgres_password` to the `secrets`
  volume: `POSTGRES_PASSWORD` from `.env` when set, otherwise 40 random characters, generated once and kept.
- PostgreSQL reads it through `POSTGRES_PASSWORD_FILE`; the app reads it through Spring's `configtree` import
  (`OWNLEDGER_SECRETS_DIR`). The volume is mounted read-only into both and into nothing else.
- Later generated secrets (for example the key that encrypts notification URLs) use the same volume.

## Consequences

- Zero-configuration install, and every install has its own password.
- The password lives in a Docker volume; backups of the volumes include it (docs/deployment.md).
- Changing `POSTGRES_PASSWORD` after the first start does not change the database user's password; the docs
  say how (`ALTER USER`).

## Alternatives considered

- **A fixed default password**: identical on every install.
- **Requiring `.env` before the first start**: one more step, and the most common support question.
- **Trust authentication on the internal network**: any container on the network could read the data.
