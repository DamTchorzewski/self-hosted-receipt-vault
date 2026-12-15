# Changelog

All notable changes to OwnLedger. The format follows [Keep a Changelog](https://keepachangelog.com) and the
versions follow [SemVer](https://semver.org).
## [1.0.0] - 2026-12-15

### Features

- **api:** Add the application skeleton with health, contract and module checks
- **web:** Add the app shell with navigation, themes and empty states
- **api:** Add accounts, spaces, roles and sessions with leak tests
- **web:** Add sign-in, sign-up, invitations, space switch and settings
- **web:** Restyle the app in Titanium Bronze
- **api:** Add documents with storage, text reading and full-text search
- **web:** Add the inbox, documents, document page and search
- **api:** Read the details of documents with rules and an optional local LLM
- **web:** Review the details read from documents
- **api:** Track items, their expenses and what they cost
- **web:** Show items, their costs and value over time
- **api:** Track warranties and send reminders through Apprise
- **web:** Show warranties on a calendar and set up reminders
- **api:** Export items for a claim or a sale
- **api:** Find documents by meaning with the local model
- **web:** Export items and search documents by meaning
- **api:** Keep where each read line sits on the scan
- **web:** Mark the lines the details were read from on the scan
- **web:** Straighten a camera photo to the receipt's edges before upload
- **api:** Find Polish words in any form
- **api:** Send security headers and slow down repeated sign-ins
- Back up and restore an instance with two scripts
- **api:** File a new document by what its text says

### Fixes

- **api:** Mark record fields required in the contract unless nullable
- **api:** Mark Polish words in search snippets
- **web:** Lay out a warranty row by the room it has

### Documentation

- Add the plan from bootstrap to v1.0
- Add the README, license, community files and decision records
- Describe sign-in, spaces and roles; pass their settings in compose
- Add DESIGN.md, the Titanium Bronze direction
- Document reading, storage and search settings for M2
- Document the extraction and its accuracy for M3
- Document items and the cost of ownership for M4
- Document warranties and reminders for M5
- Document exports and search by meaning for M6
- Document the scan review and Polish search
- Describe security, backups and releases for the launch
- Show the finished app in the README
