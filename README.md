<h1 align="center"><img src="docs/images/logo.svg" alt="" width="40" height="40" align="absmiddle"> OwnLedger</h1>

<p align="center"><b>Every receipt read and kept, every warranty remembered, on your own server.</b><br>
Snap a receipt or drop a PDF: OwnLedger reads the shop, date, total and lines with OCR and an optional local LLM,
reminds you before warranties and insurance end, and adds up what each thing you own really costs.</p>

<p align="center">
  <a href="https://github.com/DamTchorzewski/self-hosted-receipt-vault/actions/workflows/build.yml"><img alt="CI" src="https://img.shields.io/github/actions/workflow/status/DamTchorzewski/self-hosted-receipt-vault/build.yml?branch=main&style=flat&label=CI"></a>
  <a href="https://github.com/DamTchorzewski/self-hosted-receipt-vault/releases"><img alt="Latest release" src="https://img.shields.io/github/v/release/DamTchorzewski/self-hosted-receipt-vault?style=flat&color=9a5b07&include_prereleases"></a>
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-9a5b07?style=flat"></a>
  <a href="https://spring.io/projects/spring-boot"><img alt="Java 25, Spring Boot 4.2" src="https://img.shields.io/badge/Java%2025-Spring%20Boot%204.2-9a5b07?style=flat"></a>
  <a href="https://vuejs.org"><img alt="Vue 3" src="https://img.shields.io/badge/Vue-3-9a5b07?style=flat"></a>
  <a href="https://github.com/DamTchorzewski/self-hosted-receipt-vault/pkgs/container/self-hosted-receipt-vault"><img alt="Docker: amd64, arm64" src="https://img.shields.io/badge/Docker-amd64%20%7C%20arm64-9a5b07?style=flat"></a>
</p>

<p align="center">
  <img src="docs/images/hero.gif" alt="A tour of OwnLedger: a laptop invoice with the lines its details were read from, the cost of a car over time, the warranty calendar, the items and the overview" width="880">
</p>

> **Status:** `1.0.0` is prepared on `develop` and waits for the release; the repository stays private until then. What
> works is in [docs/status.md](docs/status.md); the scope is in [docs/plan.md](docs/plan.md).

## Features

- **Receipts read for you**: Tesseract OCR in Polish and English for photos and scans, the text layer of PDFs, then
  the shop, tax id, number, date, total, VAT, warranty, serial number and the bought lines, by rules first and an
  optional local LLM in Ollama second. Every field says how sure it is and why; you confirm, and corrections are
  remembered ([accuracy](docs/extraction.md)).
- **See where each detail came from**: the scan is drawn with every read line outlined and the lines the details
  came from marked.
- **Phone capture**: a camera photo is straightened to the receipt's edges before upload (drag the corners if
  needed); the web app installs as a PWA.
- **Warranties that remind you**: warranty and statutory warranty from the confirmed receipt, plus insurance,
  inspections and services, on a list and a calendar; reminders before they end to e-mail, Telegram, Discord,
  Gotify, ntfy and 90+ more through Apprise, with quiet hours.
- **What things really cost**: items with their receipt, serial number and expenses (upgrades, service, parts,
  insurance, energy); value today after straight-line or declining-balance depreciation; cost of owning per month
  and per year, with charts.
- **Claim or sale in one click**: a PDF summary and a ZIP with every receipt and document of the chosen items.
- **Search**: full text over everything, Polish words in any form ("piłę" finds "piły") and, with the local
  model, by meaning ("the drill I bought last spring").
- **Spaces and roles**: a home and a company kept apart, members as owner, editor or viewer; single sign-on
  through OpenID Connect; API tokens for scripts.
- **Yours to run**: `docker compose up -d`, no configuration, no telemetry, backups and restore in two scripts.

## How it compares

[Paperless-ngx](https://github.com/paperless-ngx/paperless-ngx) archives documents, and
[Homebox](https://github.com/sysadminsmedia/homebox) keeps a home inventory; OwnLedger sits between them. Facts are
from their own documentation in their repositories, checked on 2026-12-16.

|                      | OwnLedger                                               | Paperless-ngx                                                       | Homebox                                  |
| -------------------- | ------------------------------------------------------- | ------------------------------------------------------------------- | ---------------------------------------- |
| Focus                | receipts, warranties and the cost of what you own       | a searchable archive of any document                                | an inventory of items and where they are |
| License              | MIT                                                     | GPL-3.0                                                             | AGPL-3.0                                 |
| OCR                  | Tesseract (Polish and English)                          | Tesseract (100+ languages), Azure AI opt-in                         | not described                            |
| Fields from receipts | shop, date, total, VAT, lines, warranty, serial number  | tags, correspondents and types by machine learning; LLM suggestions | not described; details typed in          |
| Warranties           | from the receipt, plus insurance and inspections        | not described                                                       | warranty details per item                |
| Reminders            | before any of them ends, through Apprise (90+ channels) | not described                                                       | maintenance reminders through Shoutrrr   |
| Costs per item       | expenses, depreciation, cost of owning per month        | not described                                                       | purchase and sale details, maintenance   |
| Export               | PDF summary and ZIP with the receipts, per item or many | not described on its feature list                                   | CSV (without attachments)                |
| Users                | spaces with owner, editor and viewer; OIDC              | users with global and per-document permissions                      | users; OIDC                              |
| Database             | PostgreSQL with pgvector                                | not described on its feature list                                   | SQLite, or PostgreSQL                    |

## About

OwnLedger (repository: `self-hosted-receipt-vault`) is a self-hosted vault for the paper trail of a household or a
small company. It keeps the original receipt next to the item it paid for, so a warranty claim, an insurance case or
a sale is one export away, and it tells you before a warranty, an insurance or an inspection runs out.

- **Self-hosted, no telemetry**: three containers (app, PostgreSQL, Apprise) and an optional fourth for the local
  LLM; nothing leaves your server unless you set it up ([privacy](docs/privacy.md), [security](docs/security.md)).
- **Works without AI**: the rules read receipts on any machine (87.5 % of the fields of receipts they never saw);
  the local LLM fills more on crumpled photos when you have the hardware.

## Tech stack

|          |                                                                                       |
| -------- | ------------------------------------------------------------------------------------- |
| Stack    | Java 25, Spring Boot 4.2, Spring Modulith 2.2, Spring AI 2.1, Gradle (Kotlin DSL)     |
| UI       | Vue 3, TypeScript, Vite, Tailwind CSS 4, TanStack Query and Table, ECharts, PWA       |
| Data     | PostgreSQL 18 with pgvector, Flyway; files on the local disk or S3-compatible storage |
| Services | Apprise API (notifications), Ollama (optional local LLM), Tesseract, Apache Tika      |
| Tests    | JUnit 5, AssertJ, Testcontainers, ArchUnit, Vitest, Playwright with axe-core          |
| Hosting  | Docker image on GHCR (amd64, arm64), `docker compose`                                 |

Code, documentation and commits are in English.

## Screenshots

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/document-dark.png"><img src="docs/images/screenshots/document-light.png" alt="OwnLedger: a laptop invoice with its read lines marked on the scan and the details read from it, each with its confidence" width="900"></picture></p>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/item-dark.png"><img src="docs/images/screenshots/item-light.png" alt="OwnLedger: a car's cost of owning per month and per year, what it has cost and its value over time" width="440"></picture> <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/warranties-dark.png"><img src="docs/images/screenshots/warranties-light.png" alt="OwnLedger: the warranty calendar with the car inspection due this month" width="440"></picture></p>

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/items-dark.png"><img src="docs/images/screenshots/items-light.png" alt="OwnLedger: the items table with price, value today, cost per month and the last twelve months" width="440"></picture> <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/inbox-dark.png"><img src="docs/images/screenshots/inbox-light.png" alt="OwnLedger: the inbox with the upload area and the documents waiting for review" width="440"></picture></p>

On a phone, a receipt photo is straightened before it is sent:

<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/capture-dark.png"><img src="docs/images/screenshots/capture-light.png" alt="OwnLedger on a phone: a receipt photo with its four corners found, ready to be straightened" width="280"></picture> <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/screenshots/item-phone-dark.png"><img src="docs/images/screenshots/item-phone-light.png" alt="OwnLedger on a phone: the car's costs" width="280"></picture></p>

Every view in both themes is in [docs/images/screenshots](docs/images/screenshots); all data in them is made up.

## Quick start

```bash
mkdir ownledger && cd ownledger
base=https://github.com/DamTchorzewski/self-hosted-receipt-vault/releases/latest/download
curl -fsSLO "$base/docker-compose.yml"
mkdir scripts && curl -fsSL -o scripts/backup.sh "$base/backup.sh" -o scripts/restore.sh "$base/restore.sh"
docker compose up -d   # then open http://localhost:8080 and create the first account
```

No configuration is needed: the database password is generated on the first start. For the local LLM, set
`OLLAMA_URL=http://ollama:11434` in `.env` and run `docker compose --profile ai up -d`
([extraction](docs/extraction.md)). HTTPS, updates and backups:
[docs/deployment.md](docs/deployment.md).

From source: `pnpm install`, then `pnpm dev:api` and `pnpm dev:web`. Requirements: JDK 25 (Gradle downloads it if
missing), Node 22 (`.nvmrc`), pnpm 11 (`packageManager`), Docker.

## Scripts

| Command             | Does                                                                                                                        |
| ------------------- | --------------------------------------------------------------------------------------------------------------------------- |
| `pnpm dev:api`      | API on :8080, starting PostgreSQL and Apprise from `compose.dev.yaml`                                                       |
| `pnpm dev:web`      | web app on :5173, forwarding `/api` to :8080                                                                                |
| `pnpm check`        | formatting, Error Prone + NullAway, ESLint, types, unit tests                                                               |
| `pnpm test:it`      | integration tests against PostgreSQL (Testcontainers, needs Docker)                                                         |
| `pnpm test:e2e`     | Playwright, desktop and mobile, WCAG 2.2 AA, under the production CSP                                                       |
| `pnpm build`        | web app and the executable jar (`backend/build/libs/ownledger.jar`)                                                         |
| `pnpm build:image`  | Docker image `ghcr.io/damtchorzewski/self-hosted-receipt-vault:dev`                                                         |
| `pnpm test:stack`   | `docker compose up` from empty volumes: sign-up, OCR, backup and restore                                                    |
| `pnpm api:contract` | rewrites the OpenAPI contract and the TypeScript types after an API change                                                  |
| `pnpm release`      | prepares a release: version, changelog, notes and the pull request ([deployment](docs/deployment.md#releasing-maintainers)) |
| `pnpm changelog`    | `CHANGELOG.md` from the commits (git-cliff)                                                                                 |

`scripts/backup.sh` and `scripts/restore.sh` run on the server; `scripts/demo-receipts.py`, `demo-seed.mjs`,
`readme-images.mjs` and `hero-gif.py` make the README pictures from a made-up household.

## Configuration

Every setting is optional; copy [`.env.example`](.env.example) to `.env` to change one. The full list:
[docs/configuration.md](docs/configuration.md).

| Name                | Default         | What                                                            |
| ------------------- | --------------- | --------------------------------------------------------------- |
| `OWNLEDGER_PORT`    | `8080`          | host port                                                       |
| `OWNLEDGER_VERSION` | `latest`        | image tag to run                                                |
| `TZ`                | `Europe/Warsaw` | time zone of dates and reminders                                |
| `OWNLEDGER_SIGNUP`  | `invite`        | who may create an account after the first one                   |
| `OLLAMA_URL`        | empty           | the local LLM for extraction and search by meaning; empty = off |
| `POSTGRES_PASSWORD` | generated       | database password, read on the first start                      |

## Structure

```
backend/                 Spring Boot application (Gradle subproject)
  src/main/java/pl/damreboot/ownledger/   one package per module: api/ + internal/ ★
  src/main/resources/db/migration/        Flyway migrations ★
  src/test/  src/integrationTest/         unit and Testcontainers tests
web/                     Vue 3 PWA, built into the backend image
  src/pages/  src/components/  src/api/   pages ★, components, typed API client
  tests/e2e/                              Playwright specs
scripts/                 backup and restore, release, compose smoke test, README pictures
docs/                    documentation and decision records (adr/)
docker-compose.yml       the self-hosted stack ★
Dockerfile               multi-stage image (web, API, JRE runtime)
```

A modular monolith checked by Spring Modulith and ArchUnit, asynchronous work on persisted events and a PostgreSQL
job queue instead of a broker, files behind a storage port: [docs/architecture.md](docs/architecture.md).

## Branches and workflows

Work happens on `<type>/<topic>` branches merged into `develop` by pull request, and releases go from `develop` to
`main` (`standards/git.md`, `release.md`). CI ([ci.yml](.github/workflows/ci.yml)) runs on pull requests;
[build.yml](.github/workflows/build.yml) builds the image and proves `docker compose up`, backup and restore on `main`
and `develop`; [release.yml](.github/workflows/release.yml) tags and publishes a version when it reaches `main`.

**Departures from the standards (and why)**

- No `deploy.yml` and no `weekly.yml`: OwnLedger is self-hosted, there is no instance of ours to deploy or check;
  `build.yml` builds and smoke-tests the image instead.
- A release candidate is tagged by hand on the release commit (`v1.0.0-rc.1`), so the image can be tried on a clean
  machine before the release PR; stable versions are tagged by `release.yml` only.
- No live demo: the screenshots and the hero GIF come from a seeded instance of the real image.

## Documentation

| File                                      | Covers                                               |
| ----------------------------------------- | ---------------------------------------------------- |
| [DESIGN.md](DESIGN.md)                    | the visual direction: palette, type, screens         |
| [plan.md](docs/plan.md)                   | the roadmap to 1.0: scope, milestones, risks         |
| [status.md](docs/status.md)               | what works, what is next, owner steps; dated         |
| [architecture.md](docs/architecture.md)   | containers, modules, cross-cutting rules             |
| [decisions.md](docs/decisions.md)         | index of the decision records and other decisions    |
| [adr/](docs/adr/)                         | architecture decision records                        |
| [extraction.md](docs/extraction.md)       | how receipts are read and how accurate it is         |
| [configuration.md](docs/configuration.md) | every setting, its default and effect                |
| [deployment.md](docs/deployment.md)       | install, HTTPS, update, backup, releasing, workflows |
| [security.md](docs/security.md)           | what the app protects and what you must do           |
| [privacy.md](docs/privacy.md)             | what stays on your server and what may leave it      |
| [testing.md](docs/testing.md)             | test levels, commands, rules                         |
| [frontend.md](docs/frontend.md)           | tokens as built, contrast, web app structure         |
| [repository.md](docs/repository.md)       | GitHub identity and the owner's settings checklist   |

Working files stay in the git-ignored `.scratch/`.

## Contributing

Contributions are welcome: read [.github/CONTRIBUTING.md](.github/CONTRIBUTING.md), and look for issues labelled
`good first issue`. Security reports: [.github/SECURITY.md](.github/SECURITY.md).

## License

[MIT](LICENSE) © 2026 DamReboot IT Damian Chabracki.

---

<p align="center"><a href="https://damreboot.pl"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/company-dark.svg"><img src="docs/images/damreboot/company-light.svg" alt="damreboot.pl: company website" height="36"></picture></a><a href="https://www.linkedin.com/in/damian-tchorzewski-3b2388275/"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/linkedin-dark.svg"><img src="docs/images/damreboot/linkedin-light.svg" alt="LinkedIn: let's connect" height="36"></picture></a><a href="mailto:damianchabracki@gmail.com"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/email-dark.svg"><img src="docs/images/damreboot/email-light.svg" alt="E-mail: write to me" height="36"></picture></a></p>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/engineered-dark.svg"><img src="docs/images/damreboot/engineered-light.svg" alt="" height="33" align="middle"></picture> Engineered by <b>Damian Chabracki</b> (DamReboot IT)
</p>
