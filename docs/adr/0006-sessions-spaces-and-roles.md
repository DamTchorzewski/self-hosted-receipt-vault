# Cookie sessions, spaces with three roles, and isolation checked per endpoint

Status: accepted
Date: 2026-12-14

## Context

OwnLedger keeps receipts and documents of a household or a small company. Several people share an instance, and
some of them share a space (Home, Company) while others must never see it. The web app is served from the same
origin as the API; scripts and other tools (a backup job, Home Assistant) call the API too. Self-hosters often
run behind an identity provider (Authentik, Keycloak, Pocket ID) and often on plain HTTP inside a home network.

## Decision

- **Browser sessions** in an `HttpOnly; SameSite=Lax` cookie stored by Spring Session JDBC, so a restart or an
  update signs nobody out. Over HTTPS the cookie is `__Host-ownledger_session` and `Secure`; over plain HTTP,
  where a browser would drop a `__Host-` cookie, it is `ownledger_session`. Idle timeout 7 days, hard expiry 30
  days (`SessionExpiryFilter`). No token in `localStorage`.
- **CSRF**: Spring Security's single-page-app setup (double-submit `XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header).
- **Passwords**: Argon2id (`{argon2}` prefix, room for a later algorithm); an unknown e-mail costs the same time
  as a wrong password and gets the same answer.
- **Sign-up**: the first account is the instance administrator and needs nothing; later accounts need an
  invitation link unless `OWNLEDGER_SIGNUP=open`. Invitation links and API tokens are 256 random bits with a
  prefix (`oli_`, `olt_`) for secret scanners; only their SHA-256 is stored.
- **OIDC** (optional, `OIDC_ISSUER_URI` + `OIDC_CLIENT_ID`): authorization code with PKCE through Spring Security;
  the provider decides who may sign in, so its users get an account on first sign-in. An identity is linked by
  the provider's subject, or to an existing account only when the provider confirms the e-mail.
- **API tokens** authenticate one request (`Authorization: Bearer olt_…`), never create a session, and need no
  CSRF token; a wrong token is a 401, never an anonymous request.
- **Spaces and roles**: Owner ⊃ Editor ⊃ Viewer. Every endpoint under `/api/spaces/{spaceId}` declares its least
  role with `@SpaceRole`, checked by one interceptor before the controller: not a member (or no such space) → 404
  with the same body, so a space's existence is not revealed; a lower role → 403; no annotation → Owner (fail
  closed). The role is published in the OpenAPI contract as `x-space-role`.
- **Proof**: `SpaceIsolationIT` reads the contract and calls every space endpoint as a non-member, as every role
  and signed out, so a new endpoint is tested the day it is added. An ArchUnit rule requires every repository
  method outside the `spaces` module to take a `SpaceId`.

## Consequences

- One query per request checks the membership; with the primary key `(space_id, user_id)` it is an index lookup.
- Row-level security in PostgreSQL was considered and left out: it would need a per-request database setting
  through the connection pool and would hide mistakes from the tests instead of failing them. The ArchUnit rule
  and the contract-driven test cover the same risk where it is written.
- JWTs were rejected for the browser: they cannot be revoked without a server-side list, which is a session.
