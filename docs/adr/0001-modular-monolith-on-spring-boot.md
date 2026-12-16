# Build OwnLedger as a modular monolith on Spring Boot 4 and Java 25

Status: accepted
Date: 2026-12-14

## Context

OwnLedger runs on one person's homelab or a small VPS. It has several business areas (documents, extraction,
items, warranties, notifications, spaces, exports, search) that must not leak into each other, and a few slow
jobs (OCR, a local LLM, sending reminders). It must be easy to run (`docker compose up -d`) and easy for an
outside contributor to read.

## Decision

- One deployable Spring Boot 4.2 application on Java 25 (LTS), built with Gradle (Kotlin DSL, version catalog,
  dependency locking, configuration cache).
- Modules by business capability under `pl.damreboot.ownledger.<module>`, each with an `api` package (its public
  types, a Spring Modulith named interface) and an `internal` package. `shared` holds plain value types only.
- Boundaries are checked on every build: `ApplicationModules.verify()` (Spring Modulith 2.2) and ArchUnit rules
  for what Modulith does not cover (`ModularityTest`, `ArchitectureTest`).
- Modules talk through their `api` package or application events; long work is asynchronous
  ([0002](0002-no-message-broker.md)).
- Code quality is enforced by the compiler: Error Prone with NullAway on `@NullMarked` packages (JSpecify),
  `-Werror`, Spotless with palantir-java-format.

## Consequences

- One process, one database, one image: simple to deploy, back up and debug.
- A module can later be extracted behind its `api` if it ever needs to scale alone; nothing in v1 needs that.
- Contributors must respect the module rules; a violation fails `pnpm test`.

## Alternatives considered

- **Microservices**: many images, network calls and a broker for a single-user homelab app; all cost, no gain.
- **A plain layered monolith** (`controller/service/repository`): no boundary between business areas, so space
  scoping and the extraction pipeline would bleed into everything.
- **Quarkus or Micronaut**: smaller footprint, but Spring Modulith, Spring AI and Spring Security cover the
  plan directly, and the standard of the company is Spring Boot (`standards/java.md`).
