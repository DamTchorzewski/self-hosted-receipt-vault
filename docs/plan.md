# OwnLedger plan

Roadmap from an empty repository to the public `v1.0.0`, written on 2026-12-14 before any code. Each architecture
choice becomes an ADR in `docs/adr/` when it is built. Standards: `reops/standards/` (above all `open-source.md`,
`java.md`, `git.md`, `workflows.md`, `security.md`, `env.md`, `testing.md`).

## Product

**OwnLedger** is a self-hosted vault for receipts, invoices, warranties and the things you own: drop a photo or PDF,
and it reads the shop, date, total and line items for you, tracks warranty and service dates, adds up what each item
really costs over its life, and reminds you before anything expires.

- Repository: `self-hosted-receipt-vault`, MIT, holder DamReboot IT Damian Chabracki, private until `v1.0.0`.
- About: `Self-hosted receipt, warranty, and asset TCO tracker powered by OCR and local AI. Never miss a warranty expiration again.`
- Topics: `java`, `spring-boot`, `spring-ai`, `self-hosted`, `docker`, `ocr`, `ollama`, `postgresql`, `homelab`,
  `warranty-tracker`, `receipts`, `personal-finance`.
- Competes with: Paperless-ngx (documents), Homebox (inventory). The edge: receipts + warranties + items + real cost
  of ownership in one tool, with structured extraction instead of a wall of text.
- Website: the documentation; a read-only demo instance later (`1.x`).

## Scope of v1.0

**Must-have**

1. Upload receipts, invoices and documents: drag and drop, multi-file, e-mail-in later; from a phone through the PWA
   camera (edge detection and perspective correction in the browser).
2. Text extraction: Apache Tika for born-digital PDFs, Tesseract (Polish + English) for photos and scans; full-text
   search (PostgreSQL `tsvector`, Polish and English configurations), tags, categories, filters.
3. Warranty, statutory warranty (rękojmia), insurance and inspection dates with a calendar view.
4. `docker compose up -d` starts everything; backups and restore documented and scripted.

**Killer features**

1. **Structured extraction**: shop, tax id, date, total, currency, VAT, line items, warranty period, filled into the
   form for the user to confirm. Pipeline: rules and regexes first (fast, free), then an optional local LLM through
   **Spring AI** (Ollama, vision model for photos) with Structured Output into Java records; every field carries its
   confidence and source; the user's corrections are kept as examples.
2. **Items and TCO**: an item (car, bike, PC) collects purchase, service, parts, insurance, fuel/energy; the app shows
   cost per month and year, the share per category, and the estimated value (straight-line or declining-balance
   depreciation, editable).
3. **Notifications**: warranty ending, inspection, recurring service, sent to e-mail, Telegram, Discord, Gotify, ntfy or
   a webhook through an **Apprise** sidecar (one API, 90+ channels); per-user rules and quiet hours.
4. **"Claim / Sale" export**: one click builds a PDF summary + ZIP with the receipts, photos, serial numbers and
   warranty terms of an item or a set of items.
5. **Spaces and roles**: separate or shared spaces (Home, Company), members with Owner / Editor / Viewer roles; every
   query is scoped to the space and tested for leaks.
6. **Semantic search** (pgvector, embeddings from the local model): "the drill I bought last spring".

**Not in v1.0**: bank sync, accounting/tax features, a native mobile app, multi-instance clustering.

## Architecture (modular monolith, `standards/java.md`)

```
backend/  (Gradle, Spring Boot)
  documents/      upload, storage, thumbnails, Tika/Tesseract text, search index
  extraction/     rules → LLM pipeline, confidence, review queue, corrections
  items/          items, expenses, TCO and depreciation
  warranties/     coverage periods, reminders schedule
  notifications/  rules, Apprise client, delivery log
  spaces/         users, spaces, memberships, roles (Spring Security)
  exports/        claim/sale PDF (OpenPDF) and ZIP
  search/         full-text + semantic
  shared/
web/      (the PWA front end, built into the backend's static resources: one image)
```

- **Storage**: a `BlobStore` port with a local file system adapter (default) and an S3-compatible adapter (AWS S3,
  Backblaze B2, Garage, SeaweedFS). Not MinIO as the default: its community edition stopped publishing images and went
  into maintenance in 2025 (ADR records the choice).
- **Async work** without an extra broker: Spring Modulith events with the persisted publication registry, and the job
  queue in PostgreSQL (`FOR UPDATE SKIP LOCKED`, e.g. db-scheduler), retried with Resilience4j. A self-hosted stack
  stays at three containers by default (app, postgres, apprise), Ollama behind a Compose profile. RabbitMQ/Kafka are
  rejected for v1 in an ADR (weight for a homelab), with the port kept so they can be added.
- **Auth**: local accounts (Argon2 password hashes, `HttpOnly` session cookie, CSRF) and optional OIDC (Authentik,
  Keycloak, Pocket ID); API tokens for scripts.
- REST API with OpenAPI (springdoc); `ProblemDetail` errors; Actuator health.

## Front end

Vue 3 + TypeScript + Vite, Tailwind CSS 4 + shadcn-vue, TanStack Query (vue-query), Vue Router, a client generated
from the OpenAPI contract (openapi-typescript), vite-plugin-pwa; Vitest and Playwright as in `standards/testing.md`.
Chosen to share the design system work with FrameCraft; the session may propose another framework in an ADR before M3.

## Stack (check the current versions when bootstrapping)

Java 25 LTS, Spring Boot 4.x, Spring AI (the line matching Boot 4), Spring Modulith, Spring Security, Spring Data JPA +
Hibernate, PostgreSQL 17/18 + pgvector, Flyway, Apache Tika, Tess4J (Tesseract in the image), MapStruct,
Resilience4j, OpenPDF, springdoc-openapi, Testcontainers, ArchUnit, JUnit 5, AssertJ, Gradle (Kotlin DSL).

## Milestones

| #   | Branch                   | Delivers                                                                                                                                    | Done when                                                                          |
| --- | ------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------- |
| M0  | `chore/bootstrap`        | Gradle project per `java.md`, `web/` app shell, package.json wrapper, CI, compose, `.github/` community files, docs skeleton, ADR 0001-0003 | `pnpm check`, `pnpm test:it` and CI green; `docker compose up -d` serves the shell |
| M1  | `feat/spaces-auth`       | users, spaces, roles, sessions, OIDC option, space scoping with leak tests                                                                  | security tests for every role; OpenAPI published                                   |
| M2  | `feat/documents`         | upload, blob store adapters, thumbnails, Tika + Tesseract, full-text search, tags                                                           | Testcontainers tests with fixture receipts (PL/EN)                                 |
| M3  | `feat/extraction`        | rules + Spring AI pipeline, review UI, confidence, corrections                                                                              | field accuracy measured on a fixture set, reported in docs                         |
| M4  | `feat/items-tco`         | items, expenses, TCO and depreciation, charts                                                                                               | calculations unit-tested with worked examples                                      |
| M5  | `feat/warranties-alerts` | coverage periods, calendar, notification rules, Apprise sidecar, delivery log                                                               | e2e with a fake Apprise; reminders scheduled correctly across DST                  |
| M6  | `feat/exports-search`    | claim/sale PDF + ZIP, semantic search with pgvector                                                                                         | export snapshot tests; search relevance fixtures                                   |
| M7  | `chore/launch`           | backup/restore scripts, hardening (security headers, rate limits), README with hero GIF, docs, multi-arch image, `v1.0.0`                   | `open-source.md` launch checklist complete                                         |

## Risks

| Risk                                     | Answer                                                                             |
| ---------------------------------------- | ---------------------------------------------------------------------------------- |
| OCR quality on crumpled thermal receipts | image preprocessing (deskew, threshold), vision LLM option, easy manual correction |
| LLM hardware needs                       | optional profile; rules-only mode works fully; small model recommended in docs     |
| data loss on a homelab                   | documented backup (pg_dump + blobs), restore tested in CI                          |
| tenant data leaks                        | every repository method takes the space; ArchUnit rule + tests per role            |

## Owner steps

GitHub settings from `docs/repository.md`; GHCR package visibility at the launch; switching to public.
