# Deployment

How to install, update, back up and release OwnLedger. Settings are in [configuration.md](configuration.md).

## Install

Requirements: Docker with the Compose plugin, 2 GB of RAM (8 GB more for the optional local LLM),
`linux/amd64` or `linux/arm64`.

```bash
mkdir ownledger && cd self-hosted-receipt-vault
curl -fsSLO https://github.com/DamTchorzewski/self-hosted-receipt-vault/releases/latest/download/docker-compose.yml
docker compose up -d
```

Open `http://<host>:8080`. Put it behind your reverse proxy (Caddy, Traefik, nginx) for HTTPS; the app reads
`X-Forwarded-*` headers.

- `init` writes a random database password into the `secrets` volume on the first start, then exits.
- `postgres` keeps its data in the `postgres` volume, `app` keeps files in the `data` volume.
- `apprise` sends notifications; it keeps no state.
- `docker compose --profile ai up -d` adds Ollama for the local LLM.

## Update

```bash
docker compose pull && docker compose up -d
```

Database migrations run on start. To stay on a line, set `OWNLEDGER_VERSION=1.0` in `.env`.

## Backup and restore

Scripted in M7 ([status.md](status.md)). Until then: `docker compose exec postgres pg_dump -U ownledger
ownledger > ownledger.sql` and a copy of the `data` and `secrets` volumes.

## Releasing (maintainers)

1. On a working branch: bump `version=` in `gradle.properties` and `package.json`, run `pnpm changelog`,
   commit `chore(release): vX.Y.Z`, merge into `develop` with a pull request.
2. Release pull request `develop` → `main` (merge commit), then tag the merge commit:
   `git tag -a vX.Y.Z -m "vX.Y.Z" && git push origin vX.Y.Z`.
3. `release.yml` runs CI, pushes `ghcr.io/damtchorzewski/self-hosted-receipt-vault:X.Y.Z`, `:X.Y` and `:latest` (amd64 + arm64,
   SBOM, provenance) and creates the GitHub Release with `docker-compose.yml`, `.env.example` and checksums.

Rollback: set `OWNLEDGER_VERSION` to the previous version and `docker compose up -d`. A release whose migration
cannot be undone says so in its notes; restore the backup taken before the update.

## Workflows

| File          | Runs on                   | Does                                             | Secrets        |
| ------------- | ------------------------- | ------------------------------------------------ | -------------- |
| `ci.yml`      | pull requests, called     | format, lint, types, unit, integration, e2e      | none           |
| `build.yml`   | push to `main`, `develop` | CI, Docker image, `docker compose up` smoke test | none           |
| `release.yml` | `v*` tags                 | CI, multi-arch image to GHCR, GitHub Release     | `GITHUB_TOKEN` |

There are no repository secrets or variables; the image is pushed with the built-in token.
