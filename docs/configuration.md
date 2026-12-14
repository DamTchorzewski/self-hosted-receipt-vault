# Configuration

Every setting of an OwnLedger instance, where it is set and what an empty value does. The names are listed,
empty, in [`.env.example`](../.env.example); copy it to `.env` next to `docker-compose.yml`. No setting is
required: an empty `.env` (or none) gives a working instance.

## Instance

| Name                    | Default                  | What                                                                |
| ----------------------- | ------------------------ | ------------------------------------------------------------------- |
| `OWNLEDGER_PORT`        | `8080`                   | host port of the web app and the API                                |
| `OWNLEDGER_VERSION`     | `latest`                 | image tag to run (`1.0.0`, or `1.0` for the latest patch)           |
| `TZ`                    | `Europe/Warsaw`          | time zone for dates and reminders (IANA name)                       |
| `OWNLEDGER_SECRETS_DIR` | `/run/ownledger-secrets` | folder of generated secrets, one file per setting (compose sets it) |

## Database

| Name                | Default     | What                                                                                                                                  |
| ------------------- | ----------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| `POSTGRES_PASSWORD` | generated   | password of the database user; empty = 40 random characters on the first start ([ADR 0005](adr/0005-generated-secrets-in-compose.md)) |
| `POSTGRES_DB`       | `ownledger` | database name                                                                                                                         |
| `POSTGRES_USER`     | `ownledger` | database user                                                                                                                         |
| `POSTGRES_HOST`     | `localhost` | host, when the jar runs without compose (compose sets `postgres`)                                                                     |
| `POSTGRES_PORT`     | `5432`      | port, when the jar runs without compose                                                                                               |

`POSTGRES_PASSWORD` is read once, when the database is created. To change it later, run
`docker compose exec postgres psql -U ownledger -c "ALTER USER ownledger PASSWORD '<new>'"`, then write the same
value to `.env` and run `docker compose up -d`.

## Accounts and sign-in

| Name                             | Default          | What                                                                                                           |
| -------------------------------- | ---------------- | -------------------------------------------------------------------------------------------------------------- |
| `OWNLEDGER_SIGNUP`               | `invite`         | who may create an account after the first one: `invite` (with an invitation link) or `open` (anyone)           |
| `OWNLEDGER_CURRENCY`             | `PLN`            | currency of a new account's first space (ISO 4217); each space can change it                                   |
| `OWNLEDGER_SESSION_IDLE_TIMEOUT` | `7d`             | a session not used for this long ends                                                                          |
| `OWNLEDGER_SESSION_MAX_AGE`      | `30d`            | a session ends after this long however much it is used                                                         |
| `OIDC_ISSUER_URI`                | empty = off      | issuer of an OpenID Connect provider (Authentik, Keycloak, Pocket ID); its discovery document is read at start |
| `OIDC_CLIENT_ID`                 | empty = off      | the client id registered at the provider                                                                       |
| `OIDC_CLIENT_SECRET`             | empty            | the client secret; empty = a public client with PKCE only                                                      |
| `OIDC_LABEL`                     | `Single sign-on` | text of the sign-in button                                                                                     |

- The first account created on an instance is its administrator and always needs no invitation.
- **OIDC**: register `<your OwnLedger URL>/login/oauth2/code/oidc` as the redirect URI at the provider, with the
  scopes `openid profile email`. A provider's user gets an account on the first sign-in; an existing account
  with the same e-mail is linked only when the provider marks the e-mail as verified.
- **HTTPS**: behind a reverse proxy that sends `X-Forwarded-Proto: https`, the session cookie is
  `__Host-ownledger_session` and `Secure`. On plain HTTP (a home network) it is `ownledger_session`.
- **API tokens** are created in Settings → API tokens and sent as `Authorization: Bearer olt_…`.

Settings for storage, OCR, the LLM and notifications are added here with the milestone that
reads them ([status.md](status.md)).
