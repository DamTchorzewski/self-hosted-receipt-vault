# Security

How OwnLedger protects the receipts and documents it keeps, and what the person running it must do. To report a
vulnerability, see [.github/SECURITY.md](../.github/SECURITY.md).

## What the app does

| Area             | How                                                                                                                                                                                                                                       |
| ---------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Passwords        | Argon2id with Spring Security's recommended parameters; never logged, never sent anywhere                                                                                                                                                 |
| Sessions         | an `HttpOnly`, `SameSite=Lax` cookie (`Secure` behind HTTPS) held in PostgreSQL; ends when idle (`OWNLEDGER_SESSION_IDLE_TIMEOUT`) and after `OWNLEDGER_SESSION_MAX_AGE` however active                                                   |
| CSRF             | double-submit cookie (`XSRF-TOKEN`) on every request that changes something; API tokens (`Authorization: Bearer olt_…`) need none because a browser never sends them on its own                                                           |
| API tokens       | stored as SHA-256 hashes; shown once; revocable from Settings                                                                                                                                                                             |
| Spaces           | every record belongs to a space and every repository method takes it (ArchUnit); a non-member gets 404, a lower role 403; `SpaceIsolationIT` calls every space endpoint as every role ([ADR 0006](adr/0006-sessions-spaces-and-roles.md)) |
| Sign-in attempts | each client address may sign in, sign up or answer an invitation 10 times in a row (`OWNLEDGER_SIGNIN_ATTEMPTS`), then once every 30 seconds; past that the answer is 429 with `Retry-After`                                              |
| Uploads          | the type is read from the file's bytes, not its name; size limited (`OWNLEDGER_MAX_UPLOAD_SIZE`); files are stored under generated keys and served with `Content-Disposition` and `nosniff`                                               |
| Secrets          | the database password is generated on the first start into a volume ([ADR 0005](adr/0005-generated-secrets-in-compose.md)); there is no default password and no secret in the image                                                       |
| Server log       | the System page reads the latest 1000 lines of the app's own log from memory (no files, no Docker socket); only the administrator of the instance gets them, anyone else 403 (`ServerLogIT`)                                              |
| Outgoing data    | nothing leaves the server unless you set it up: Apprise channels, an Ollama URL, S3 storage, OIDC ([privacy.md](privacy.md))                                                                                                              |

## Headers

Every answer carries:

| Header                       | Value                                                                                                                     |
| ---------------------------- | ------------------------------------------------------------------------------------------------------------------------- |
| `Content-Security-Policy`    | only this origin for scripts, styles, fonts, images and requests; no inline script; no framing (`frame-ancestors 'none'`) |
| `X-Content-Type-Options`     | `nosniff`                                                                                                                 |
| `X-Frame-Options`            | `DENY`                                                                                                                    |
| `Referrer-Policy`            | `same-origin`                                                                                                             |
| `Cross-Origin-Opener-Policy` | `same-origin`                                                                                                             |
| `Permissions-Policy`         | camera, microphone, geolocation, payment and USB off (the camera opens through a file input, which needs no permission)   |
| `Strict-Transport-Security`  | one year, on answers sent over HTTPS                                                                                      |

The policy allows two things beyond this origin's files: `style` attributes (Vue and the charts set positions and
colours through them) and `data:`/`blob:` images and fonts (thumbnails, the photo review, small inlined fonts).
Swagger UI at `/swagger-ui` gets a looser policy of its own, because it needs inline styles. The policy is in
`SecurityHeaders.java`; the Vite preview sends the same one, so the end-to-end tests fail on any page that breaks
it, and `SecurityHeadersTest` keeps the two equal. `SecurityIT` checks every header and the attempt limit.

## What you must do

- **HTTPS**: put OwnLedger behind a reverse proxy that terminates TLS (Caddy, Traefik, nginx) and sets
  `X-Forwarded-For` and `X-Forwarded-Proto`. Without them the attempt limit counts the proxy as one client and the
  session cookie is not marked `Secure`.
- **Do not publish port 8080** to the internet directly; publish only the proxy.
- **Back up** ([deployment.md](deployment.md#backup-and-restore)) and keep the archives where the server cannot
  delete them.
- **Update**: `docker compose pull && docker compose up -d`; releases with a security fix say so in their notes.
- **Sign-up**: keep `OWNLEDGER_SIGNUP=invite` (the default) on an instance reachable from the internet.

## Checks in CI

- `pnpm audit --prod` and the Gradle dependency locking in `ci.yml`; Dependabot (monthly, grouped, against
  `develop`) and its security updates.
- After the launch: CodeQL default setup, secret scanning with push protection, Private vulnerability reporting
  ([repository.md](repository.md)).
