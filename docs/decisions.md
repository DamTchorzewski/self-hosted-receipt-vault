# Decisions

Index of the architecture decision records in [adr/](adr/) and the decisions that are not architecture.

## Architecture decision records

| #                                                   | Decision                                                    | Status   |
| --------------------------------------------------- | ----------------------------------------------------------- | -------- |
| [0001](adr/0001-modular-monolith-on-spring-boot.md) | Modular monolith on Spring Boot 4 and Java 25               | accepted |
| [0002](adr/0002-no-message-broker.md)               | Asynchronous work without a message broker                  | accepted |
| [0003](adr/0003-blob-storage-port.md)               | Files behind a BlobStore port, local file system by default | accepted |
| [0004](adr/0004-vue-front-end.md)                   | Vue 3 web app shipped inside the API image                  | accepted |
| [0005](adr/0005-generated-secrets-in-compose.md)    | Database password generated on the first start              | accepted |
| [0006](adr/0006-sessions-spaces-and-roles.md)       | Cookie sessions, spaces with three roles, isolation tests   | accepted |
| [0007](adr/0007-reading-documents.md)               | Reading documents: PDFBox, Tesseract, db-scheduler, search  | accepted |
| [0008](adr/0008-extraction.md)                      | Details of documents: rules first, an optional local LLM    | accepted |
| [0009](adr/0009-items-and-cost-of-ownership.md)     | Items, depreciation and the cost of owning                  | accepted |
| [0010](adr/0010-warranties-and-reminders.md)        | Dates to watch and reminders through Apprise                | accepted |

## Other decisions

| Date       | Decision                                                                                                                                              |
| ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------- |
| 2026-12-16 | A release candidate (`v1.0.0-rc.1`) is tagged by hand on the release commit and published as a pre-release, to prove the image on a clean machine.    |
| 2026-12-16 | Backups are two shell scripts over `docker compose` (`pg_dump` plus a tar of `/data`), not a built-in job: they run where the operator's cron is.     |
| 2026-12-16 | Sign-in slows down per client address in memory (a token bucket); the address comes from `X-Forwarded-For`, so only the proxy may reach port 8080.    |
| 2026-12-15 | Visual direction "Titanium Bronze" from the owner's concept (DESIGN.md) replaces the M0 "archive" palette.                                            |
| 2026-12-14 | MIT license, holder DamReboot IT Damian Chabracki; repository private until `v1.0.0`.                                                                 |
| 2026-12-14 | TypeScript pinned to 6.0: `vue-tsc` builds on the JavaScript compiler API, and TypeScript 7 is the native port; re-checked at each dependency update. |
| 2026-12-14 | No `weekly.yml`: there is no hosted instance to check until the read-only demo (1.x).                                                                 |
| 2026-12-14 | Images reach GHCR only from a version tag; `main` and `develop` build the image without pushing it.                                                   |
