# Repository

The GitHub repository `DamTchorzewski/self-hosted-receipt-vault`: what it says about itself and the settings that cannot live in
its files. The settings are **owner steps**: work through the checklist in order and tick each line. Standards:
`standards/github-settings.md` and `standards/open-source.md`.

## Identity

| Field       | Value                                                                                                                                                     |
| ----------- | --------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Visibility  | **private** until the launch checklist in [status.md](status.md) is done, then public (owner)                                                             |
| Description | Self-hosted receipt, warranty, and asset TCO tracker powered by OCR and local AI. Never miss a warranty expiration again.                                 |
| Website     | the documentation until the read-only demo exists (1.x)                                                                                                   |
| Topics      | `java`, `spring-boot`, `spring-ai`, `self-hosted`, `docker`, `ocr`, `ollama`, `postgresql`, `homelab`, `warranty-tracker`, `receipts`, `personal-finance` |
| License     | MIT, DamReboot IT Damian Chabracki                                                                                                                        |

The description was set when the repository was created (2026-12-14). Topics:

```bash
gh repo edit DamTchorzewski/self-hosted-receipt-vault --add-topic java,spring-boot,spring-ai,self-hosted,docker,ocr,ollama,postgresql,homelab,warranty-tracker,receipts,personal-finance
```

## Checklist: now (private)

Applied on 2026-12-15 with the owner's approval; verify with
`gh api repos/DamTchorzewski/self-hosted-receipt-vault/rulesets`.

- [x] **1 Pull requests**: merge commits (message: pull request title and description) and rebase merging on, squash
      merging off, _Automatically delete head branches_ off.
- [x] **2 Rulesets**, Enforcement _Active_:
  - `Protect history` on `main`, `develop`: no deletion, no force push; no bypass.
  - `Protect main` on `main`: pull request required, merge method **Merge**, required checks below; bypass:
    Repository admin, _pull requests only_.
  - `Protect develop` on `develop`: pull request required, merge method **Rebase**, required checks below, branch
    up to date; bypass: Repository admin, _always_ (a docs-only pull request that starts no CI is merged with
    `gh pr merge --rebase --admin`).
  - Required checks (exact job names of `ci.yml`; renaming a job means updating the rulesets):
    `Format, lint, types, unit tests, audit`, `Integration tests (PostgreSQL, Testcontainers)`,
    `End-to-end (desktop + mobile, WCAG 2.2 AA)`.
- [x] **3 Environments**: none needed (no deploy); `release.yml` uses only the built-in token.
- [x] **4 Actions**: default workflow permissions read-only (each job asks for what it needs).
- [x] **5 Default branch**: `main`.
- [x] **6 Code security**: Dependabot alerts and Dependabot security updates on. `.github/dependabot.yml` is in the
      repository (monthly, grouped, against `develop`).
- [x] **7 Pull request creation**: collaborators only while private.
- [x] **Features**: Wiki off, Projects off, Issues on (Discussions waits for the launch).
- [x] **About**: description and topics as above.
- [x] **Labels**: `bug`, `enhancement`, `documentation`, `good first issue`, `help wanted`, `question`, `breaking`,
      `blocker`.

## Checklist: at the launch (v1.0.0)

GitHub refuses these while the repository is private, or they only make sense once it is public:

- [ ] **Social preview** (Settings → General → Social preview): upload `docs/images/social-preview.png` (1280 × 640).
- [ ] **Discussions** on, categories Announcements, Q&A, Ideas, Show and tell.
- [ ] **Code security**: _Private vulnerability reporting_ on; **CodeQL default setup** on (free once public).
- [ ] **Pull request creation**: _All users_; fork pull requests from first-time contributors need approval to run
      workflows (Settings → Actions → General).
- [ ] **Secret scanning** and **push protection** on (Settings → Code security).
- [ ] **Immutable releases** on (Settings → General), after `v1.0.0` is published.
- [ ] **GHCR package** `self-hosted-receipt-vault`: Package settings → Change visibility → **Public**; link it to this repository.
- [ ] `gitleaks detect` over the whole history is clean.
- [ ] **Visibility**: Settings → General → Danger Zone → Change visibility → Public.
- [ ] Add OwnLedger to the `DamTchorzewski` profile README.
