# Deployment

How to install, update, back up and release OwnLedger. Settings are in [configuration.md](configuration.md).

## Install

Requirements: Docker with the Compose plugin, 2 GB of RAM (8 GB more for the optional local LLM),
`linux/amd64` or `linux/arm64`.

```bash
mkdir ownledger && cd ownledger
base=https://github.com/DamTchorzewski/self-hosted-receipt-vault/releases/latest/download
curl -fsSLO "$base/docker-compose.yml"
mkdir scripts && curl -fsSL -o scripts/backup.sh "$base/backup.sh" -o scripts/restore.sh "$base/restore.sh"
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

Two scripts next to `docker-compose.yml` (in the repository and attached to every release). They need only `sh`,
`tar` and Docker; on Windows run them from Git Bash or WSL.

```bash
sh scripts/backup.sh                     # writes backups/ownledger-backup-<date>-<time>.tar.gz
sh scripts/backup.sh /mnt/nas/ownledger  # or into another folder
```

An archive holds the database (`pg_dump`, custom format), the files of the `data` volume and a manifest with the
date and the image. The stack keeps running while it is taken. The database password is not in it: a restore keeps
the password of the instance it runs on. With S3 storage the files stay in the bucket; back the bucket up with your
provider's tools.

```bash
sh scripts/restore.sh backups/ownledger-backup-20261216-120000.tar.gz
```

Restore replaces everything the instance holds (it asks you to type `restore`; `--yes` skips that): it stops the
app, drops and creates the database, restores it, empties and refills `data`, and starts the app, whose migrations
bring an older backup up to date. Restore into the same version or a newer one, never an older one.

A nightly backup with cron, keeping two weeks:

```cron
30 3 * * * cd /opt/ownledger && sh scripts/backup.sh >> backups/backup.log 2>&1 && find backups -name '*.tar.gz' -mtime +14 -delete
```

Every push to `main` and `develop` proves both scripts: the compose smoke test (`pnpm test:stack`, `build.yml`)
reads a receipt, backs up, deletes the receipt, restores and checks that the receipt and its file are back.

## Releasing (maintainers)

The flow of `standards/release.md`; nothing is tagged by hand except a release candidate.

1. On an up-to-date `develop` with a clean tree: `pnpm release 1.2.0`. It writes the version into
   `gradle.properties`, `package.json` and `web/package.json`, regenerates `CHANGELOG.md` with git-cliff, adds
   `docs/releases/v1.2.0.md` (highlights and upgrade notes, filled in by hand), commits `chore(release): v1.2.0`
   on `chore/release-v1.2.0` and opens the pull request into `develop`. Merge it with rebase after green CI.
2. Optional release candidate: tag that release commit on `develop`
   (`git tag -a v1.2.0-rc.1 -m v1.2.0-rc.1 <sha> && git push origin v1.2.0-rc.1`). `release.yml` checks the tag
   matches the version, runs CI, pushes only `:1.2.0-rc.1` and creates a pre-release. Try it on a clean machine with
   `OWNLEDGER_VERSION=1.2.0-rc.1 docker compose up -d`.
3. Release pull request `develop` → `main`, title `chore(release): v1.2.0`, merged with a merge commit.
4. `release.yml` sees version 1.2.0 on `main` without a tag: it runs CI, tags the merge commit `v1.2.0`, pushes
   `ghcr.io/damtchorzewski/self-hosted-receipt-vault:1.2.0`, `:1.2`, `:1` and `:latest` (amd64 + arm64, SBOM,
   provenance; the signed attestation only once the repository is public) pulls that image on a clean runner and runs the stack test against it (sign-up, OCR, backup, restore), and creates the GitHub Release with `docker-compose.yml`, `env.example` (save it as `.env`), `backup.sh`, `restore.sh`
   and `SHA256SUMS.txt`. A failed run is fixed and run again by hand with the tag.
5. Fast-forward `develop` to `main`.

Rollback: set `OWNLEDGER_VERSION` to the previous version and `docker compose up -d`. A release whose migration
cannot be undone says so in its notes; restore the backup taken before the update.

## Workflows

| File          | Runs on                     | Does                                                                                 | Secrets        |
| ------------- | --------------------------- | ------------------------------------------------------------------------------------ | -------------- |
| `ci.yml`      | pull requests, called       | format, lint, types, unit, integration, e2e                                          | none           |
| `build.yml`   | push to `main`, `develop`   | CI, Docker image, `docker compose up` smoke test                                     | none           |
| `release.yml` | push to `main`, `v*-*` tags | tag, CI, multi-arch image to GHCR, stack test of the published image, GitHub Release | `GITHUB_TOKEN` |

There are no repository secrets or variables; the image is pushed with the built-in token.
