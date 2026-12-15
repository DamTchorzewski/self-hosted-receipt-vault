<h1 align="center">OwnLedger</h1>

<p align="center"><b>Receipts, warranties and the things you own, on your own server.</b><br>
Drop a photo or PDF; OwnLedger reads the shop, date, total and line items, tracks warranty dates, adds up what each
item really costs, and reminds you before anything expires.</p>

<p align="center">
  <a href="https://github.com/DamTchorzewski/self-hosted-receipt-vault/actions/workflows/build.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/DamTchorzewski/self-hosted-receipt-vault/build.yml?branch=main&style=flat&label=build"></a>
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-1f3a5f?style=flat"></a>
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-1f3a5f?style=flat">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring%20Boot-4.2-1f3a5f?style=flat">
  <img alt="Vue 3" src="https://img.shields.io/badge/Vue-3-1f3a5f?style=flat">
</p>

> **Status:** in development towards `v1.0.0`; the milestones and what already works are in
> [docs/status.md](docs/status.md). The hero animation, screenshots and the release badge come with the launch.

## Features

What 1.0 delivers ([docs/plan.md](docs/plan.md)); each line moves from the plan to here as it is built.

- **Structured extraction**: shop, tax id, date, total, VAT and line items filled in for you to confirm, by rules
  first and an optional local LLM (Ollama) second, with a confidence for every field.
- **OCR in Polish and English**: Apache Tika for born-digital PDFs, Tesseract for photos and scans, full-text
  search over everything.
- **Items and total cost of ownership**: purchase, services, parts, insurance and fuel per item, cost per month,
  depreciation.
- **Reminders** before a warranty, statutory warranty, insurance or inspection ends, to e-mail, Telegram,
  Discord, Gotify, ntfy and 90+ channels through Apprise.
- **Claim or sale export**: one PDF summary plus a ZIP with the receipts, photos and serial numbers.
- **Spaces and roles**: Home and Company kept apart, members as Owner, Editor or Viewer.
- **Semantic search**: "the drill I bought last spring" (pgvector).

A comparison with Paperless-ngx and Homebox, checked on their sites, is added at the launch.

## Quick start

```bash
curl -fsSLO https://raw.githubusercontent.com/DamTchorzewski/self-hosted-receipt-vault/main/docker-compose.yml
docker compose up -d   # then open http://localhost:8080
```

No configuration is needed: the database password is generated on the first start. Settings, updates and
backups: [docs/deployment.md](docs/deployment.md).

## About

OwnLedger is a self-hosted vault for the paper trail of a household or a small company. It keeps the original
receipt next to the item it paid for, so a warranty claim, an insurance case or a sale is one export away.

- **Self-hosted, no telemetry**: three containers (app, PostgreSQL, Apprise), an optional fourth for the LLM;
  nothing leaves your server unless you configure it ([docs/privacy.md](docs/privacy.md)).
- **Works without AI**: the rules-based extraction runs on any machine; the local LLM improves photos of crumpled
  thermal receipts when you have the hardware.

## Tech stack

|          |                                                                                       |
| -------- | ------------------------------------------------------------------------------------- |
| Stack    | Java 25, Spring Boot 4.2, Spring Modulith 2.2, Spring AI 2.1, Gradle 9.9 (Kotlin DSL) |
| UI       | Vue 3, TypeScript, Vite, Tailwind CSS 4, TanStack Query, PWA                          |
| Data     | PostgreSQL 18 with pgvector, Flyway; files on the local disk or S3-compatible storage |
| Services | Apprise API (notifications), Ollama (optional local LLM), Tesseract and Apache Tika   |
| Tests    | JUnit 5, AssertJ, Testcontainers, ArchUnit, Vitest, Playwright with axe-core          |
| Hosting  | Docker image on GHCR (amd64, arm64), `docker compose`                                 |

Code, documentation and commits are in English.

## Scripts

| Command             | Does                                                                       |
| ------------------- | -------------------------------------------------------------------------- |
| `pnpm dev:api`      | API on :8080, starting PostgreSQL and Apprise from `compose.dev.yaml`      |
| `pnpm dev:web`      | web app on :5173, forwarding `/api` to :8080                               |
| `pnpm check`        | formatting, Error Prone + NullAway, ESLint, types, unit tests              |
| `pnpm test:it`      | integration tests against PostgreSQL (Testcontainers, needs Docker)        |
| `pnpm test:e2e`     | Playwright, desktop and mobile, WCAG 2.2 AA                                |
| `pnpm build`        | web app and the executable jar (`backend/build/libs/ownledger.jar`)        |
| `pnpm build:image`  | Docker image `ghcr.io/damtchorzewski/self-hosted-receipt-vault:dev`        |
| `pnpm test:stack`   | `docker compose up` from empty volumes, then health, API and web checks    |
| `pnpm api:contract` | rewrites the OpenAPI contract and the TypeScript types after an API change |

Requirements for development: JDK 25 (Gradle downloads it if missing), Node 22 (`.nvmrc`), pnpm 11
(`packageManager`), Docker.

## Configuration

Every setting is optional; copy [`.env.example`](.env.example) to `.env` to change one. The full list:
[docs/configuration.md](docs/configuration.md).

| Name                | Default         | What                                       |
| ------------------- | --------------- | ------------------------------------------ |
| `OWNLEDGER_PORT`    | `8080`          | host port                                  |
| `OWNLEDGER_VERSION` | `latest`        | image tag to run                           |
| `TZ`                | `Europe/Warsaw` | time zone of dates and reminders           |
| `POSTGRES_PASSWORD` | generated       | database password, read on the first start |

## Structure

```
backend/                 Spring Boot application (Gradle subproject)
  src/main/java/pl/damreboot/ownledger/   one package per module: api/ + internal/ ★
  src/main/resources/db/migration/        Flyway migrations ★
  src/test/  src/integrationTest/         unit and Testcontainers tests
web/                     Vue 3 PWA, built into the backend image
  src/pages/  src/components/  src/api/   pages ★, components, typed API client
  tests/e2e/                              Playwright specs
scripts/                 Gradle launcher, compose smoke test
docs/                    documentation and decision records (adr/)
docker-compose.yml       the self-hosted stack ★
Dockerfile               multi-stage image (web, API, JRE runtime)
```

## Architecture

A modular monolith checked by Spring Modulith and ArchUnit, asynchronous work on persisted events and a
PostgreSQL job queue instead of a broker, files behind a storage port. See
[docs/architecture.md](docs/architecture.md) and the decision records in [docs/adr/](docs/adr/).

## Branches and workflows

Work happens on `<type>/<topic>` branches merged into `develop` by pull request, and releases go from `develop`
to `main` (`standards/git.md`). CI runs on pull requests; `build.yml` builds the image and proves
`docker compose up` on `main` and `develop`; `release.yml` publishes a tagged version (`standards/workflows.md`).

**Departures from the standards (and why)**

- No `deploy.yml` and no `weekly.yml`: OwnLedger is self-hosted, there is no instance of ours to deploy or check;
  `build.yml` builds and smoke-tests the image instead, and images are published only from tags.
- No banner, showcase or screenshots yet: they are generated from the finished app at the launch (M7).

## Documentation

| File                                      | Covers                                             |
| ----------------------------------------- | -------------------------------------------------- |
| [plan.md](docs/plan.md)                   | the roadmap to 1.0: scope, milestones, risks       |
| [status.md](docs/status.md)               | what works, what is next, owner steps; dated       |
| [architecture.md](docs/architecture.md)   | containers, modules, cross-cutting rules           |
| [decisions.md](docs/decisions.md)         | index of the decision records and other decisions  |
| [adr/](docs/adr/)                         | architecture decision records                      |
| [configuration.md](docs/configuration.md) | every setting, its default and effect              |
| [deployment.md](docs/deployment.md)       | install, update, backup, releasing, workflows      |
| [testing.md](docs/testing.md)             | test levels, commands, rules                       |
| [DESIGN.md](DESIGN.md)                    | the visual direction: palette, type, screens       |
| [frontend.md](docs/frontend.md)           | tokens as built, contrast, web app structure       |
| [privacy.md](docs/privacy.md)             | what stays on your server and what may leave it    |
| [repository.md](docs/repository.md)       | GitHub identity and the owner's settings checklist |

Working files stay in the git-ignored `.scratch/`.

## Contributing

Contributions are welcome: read [.github/CONTRIBUTING.md](.github/CONTRIBUTING.md), and look for issues labelled
`good first issue`. Security reports: [.github/SECURITY.md](.github/SECURITY.md).

## License

[MIT](LICENSE), © 2026 DamReboot IT Damian Chabracki.

---

<p align="center"><a href="https://damreboot.pl"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/company-dark.svg"><img src="docs/images/damreboot/company-light.svg" alt="damreboot.pl: company website" height="36"></picture></a><a href="https://www.linkedin.com/in/damian-tchorzewski-3b2388275/"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/linkedin-dark.svg"><img src="docs/images/damreboot/linkedin-light.svg" alt="LinkedIn: let's connect" height="36"></picture></a><a href="mailto:damianchabracki@gmail.com"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/email-dark.svg"><img src="docs/images/damreboot/email-light.svg" alt="E-mail: write to me" height="36"></picture></a></p>

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/damreboot/engineered-dark.svg"><img src="docs/images/damreboot/engineered-light.svg" alt="" height="33" align="middle"></picture> Engineered by <b>Damian Chabracki</b> (DamReboot IT)
</p>
