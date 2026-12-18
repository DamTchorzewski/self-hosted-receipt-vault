# Status

What works, what is next and what waits for the owner, as of **2026-12-17**. The plan is in [plan.md](plan.md).

## Milestones

| #   | Milestone                    | State |
| --- | ---------------------------- | ----- |
| M0  | bootstrap                    | done  |
| M1  | spaces and authentication    | done  |
| M2  | documents                    | done  |
| M3  | extraction                   | done  |
| M4  | items and TCO                | done  |
| M5  | warranties and notifications | done  |
| M6  | exports and semantic search  | done  |
| M7  | launch                       | done  |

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

## Works (M2)

- Upload of PDF, JPEG, PNG, TIFF and WebP (drop, file picker, phone camera), the same file refused twice in a
  space; files on the `data` volume or in any S3-compatible bucket.
- Reading in the background: the PDF text layer, Tesseract OCR (Polish and English) for photos and scanned
  pages, photos turned upright, a thumbnail of the first page; retries, a reason when it fails, read again.
- Full-text search over titles, tags and text, Polish words found without accents, matched words marked;
  filters by kind and tag ([ADR 0007](adr/0007-reading-documents.md)).
- Web app: inbox, documents (grid or list), the document page (preview, original, title, kind and tags, its
  text, delete), search, and the latest documents on the overview.

## Works (M3)

- The details of every document read in the background after its text: shop, tax id, number, date, total,
  currency, VAT, item, serial number, warranty and the bought lines, by rules for Polish and English receipts
  and invoices, then by an optional local LLM in Ollama (text and the picture of the first page).
- Each field shows High / Check / Low with the reason and who read it (rules, local AI, your corrections).
- The review on the document page: confirm, edit (amounts typed the Polish way), read again; the inbox lists
  what waits for review. Corrections are remembered: a shop renamed once is named so next time, and the
  latest corrections are examples for the model ([ADR 0008](adr/0008-extraction.md)).
- Accuracy measured and published: [extraction.md](extraction.md). The header shows whether OCR and the local
  AI work.

## Works (M4)

- Items with their kind, purchase, receipt, serial number and an optional sale; expenses (upgrades, service,
  parts, insurance, energy, other) with their documents.
- What each item has cost and is worth: paid in all, value today (none, straight-line or declining-balance
  depreciation, editable), cost of owning per month and per year, the share per kind of expense, all
  unit-tested with worked examples ([ADR 0009](adr/0009-items-and-cost-of-ownership.md)).
- Web app: the items table (sort, search, kind, a sparkline of the last twelve months), the item page with
  the purchase-upgrades-care waterfall and the value curve, the item form with suggested depreciation per
  kind, "Add as an item" from a confirmed receipt, the items of a document, and the value and yearly cost of
  owning on the overview.

## Works (M5)

- Dates to watch: warranty, statutory warranty, insurance, inspection and service, with an item, a document, a
  provider and notes; inspections and service repeat every _n_ months ("done" moves them on). A confirmed
  receipt with a warranty period becomes a warranty by itself.
- Web app: the warranties page as a list (where each one stands, days left, a progress bar, filters) or a month
  calendar, the dates of an item on its page, and the next ones ending on the overview.
- Reminders through the Apprise sidecar: each person's channels (Telegram, Discord, e-mail, ntfy built from a
  few fields, any Apprise URL otherwise), a test message, time of day and zone, days before, kinds and quiet
  hours; sent once, retried three times, with a delivery log ([ADR 0010](adr/0010-warranties-and-reminders.md)).
- Proven by `RemindersIT` against a fake Apprise around the daylight saving change in Warsaw, `ReminderTimesTest`,
  `WarrantiesIT` (roles and isolation) and the e2e tests of both pages.

## Works (M6)

- Claim and sale exports of one item or many: a ZIP with a summary PDF (purchase, serial number, warranties and
  where each stands, service history, value today for a sale) and every receipt and document the items name; the
  summary alone as a PDF. From the item page, or ticked in the items table.
- Search by meaning with the local model: documents embedded in the background into pgvector, found by what they
  are about in Polish or English; time words ("last spring", "zeszłej wiosny", "w marcu 2025") narrow the dates
  ([ADR 0011](adr/0011-exports-and-semantic-search.md)).
- Proven by snapshot tests of the PDF text, `ExportsIT` (contents, roles, isolation), `TimePhrasesTest`,
  `SemanticSearchIT` against a fake Ollama, and e2e tests of both.

## Works (scan review and Polish search)

- A camera photo is straightened before upload: the receipt's edges are found on the phone, its four corners
  can be dragged or moved with the arrow keys, and the photo is warped to a flat rectangle (or sent as taken).
- The document page draws the scan with every read line outlined and the lines the details came from filled
  in bronze, with a list of them for screen readers. Line positions come from Tesseract (TSV) and PDF text
  layers.
- Search finds Polish words in any form: documents keep the dictionary forms of their words (Morfologik's
  Polish dictionary), so "piłę" finds "piły" and "łańcuchem" finds "łańcuchy". Older documents get them in a
  one-off pass at start-up.
- Proven by `edges.test.ts`, `scan.test.ts`, `OcrLayoutTest`, `LemmasTest`, `LemmaSearchIT`, `DocumentsIT` and
  e2e tests of the photo review and the marked lines.

## Works (M7)

- Security headers on every response: a strict content security policy (no inline scripts), no framing,
  same-origin referrers and openers, HSTS, and a permissions policy that allows the camera only to the page
  itself. Sign-in, sign-up and invitation acceptance slow down after `OWNLEDGER_SIGNIN_ATTEMPTS` tries per
  address ([security.md](security.md)).
- `scripts/backup.sh` and `scripts/restore.sh` save and bring back the database and the files of a running
  instance; `pnpm test:stack` proves a document deleted after a backup comes back byte for byte.
- New documents are filed as a receipt, invoice, warranty or manual by their text on the first read.
- `pnpm release <version>` prepares a release; `release.yml` tags it when it reaches `main` and publishes the
  image (amd64, arm64) and a GitHub release with the compose file, the backup scripts and checksums. A
  pre-release tag (`v1.0.0-rc.1`) publishes a pre-release image the same way.
- README with the logo, hero GIF, screenshots in both themes, a comparison checked on 2026-12-16 and a social
  preview, all made from a seeded instance of the real image by scripts in `scripts/`.
- Proven by `SecurityIT`, `SignInLimiterTest`, `SecurityHeadersTest`, `KindsTest`, `DocumentsIT`, the stack
  test with backup and restore, and all e2e tests running under the production policy.

## Works (concept pass 3)

- Desktop and phone matched closely to both concepts ([concept-review.md](concept-review.md), third pass):
  header with the build tag, centred search, one system status and the avatar menu; a sidebar with counts;
  compact figures; the receipt analysis panel with the warranty progress; the TCO and depreciation matrix; the
  Assets table and the warranty countdown.
- The phone scan at `/scan`: live back camera with lime marks and a scan line, the torch where the device has
  one, full-screen straightening, reading under a "Scanning receipt…" pill and a "Save to vault" sheet.
- The phone item page with its own top bar (share), a segmented cost bar and a compact depreciation curve.
- `GET /api/system/info` says whether the server runs in a container (`container`).
- Proven by unit tests of the camera, the warranty progress, the system status, the short amounts and confirming
  as read, and the e2e tests of the header, the scan page and the phone screens.

## Works (concept pass 2)

- A phone layout of its own after the phone concept ([frontend.md](frontend.md)): compact header, account
  sheet, tab bar, a floating "Scan receipt" button straight to the camera and the OCR flow, phone screens
  for the overview, the item and the document. The differences checked are in
  [concept-review.md](concept-review.md).
- Connected documents as chips (the receipt and the documents of an item's expenses and warranties) on the
  overview's cost panel and the item page.
- Notifications: where the person's reminders really go (the services of their Apprise channels and the days
  before), or plainly that they are off or have nowhere to go, with a link to set them up.
- System and logs: the state of each part and the latest 1000 lines of the server's own log, kept in memory,
  filtered by level and text, followed live and downloadable; for the administrator of the instance only
  (`GET /api/system/logs`, 403 for anyone else).
- Proven by `LogBufferTest`, `ServerLogIT`, unit tests of the reminder summary, connected documents and the
  phone status line, and e2e tests of every new screen on desktop and phone.

## Next

- Release `v1.0.0` (the release pull request from `develop` to `main`), then the launch steps below.

## Known limits

- The receipts the rules still misread are listed in [extraction.md](extraction.md); the local AI fills most
  of them, and each can be corrected on the review.
- Backups of an instance that keeps files in S3-compatible storage cover the database only; the bucket is
  backed up with the provider's tools ([deployment.md](deployment.md#backup-and-restore)).

## Waits for the owner

- Saying "wydanie" to merge the release pull request into `main`.
- The launch steps in [repository.md](repository.md#checklist-at-the-launch-v100): social preview upload,
  Discussions, private vulnerability reporting, CodeQL, secret scanning, the fork policy, the GHCR package
  visibility, switching the repository to public and the profile README.
