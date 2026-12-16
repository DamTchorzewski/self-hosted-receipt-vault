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

| Name                             | Default          | What                                                                                                                            |
| -------------------------------- | ---------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `OWNLEDGER_SIGNUP`               | `invite`         | who may create an account after the first one: `invite` (with an invitation link) or `open` (anyone)                            |
| `OWNLEDGER_CURRENCY`             | `PLN`            | currency of a new account's first space (ISO 4217); each space can change it                                                    |
| `OWNLEDGER_SESSION_IDLE_TIMEOUT` | `7d`             | a session not used for this long ends                                                                                           |
| `OWNLEDGER_SESSION_MAX_AGE`      | `30d`            | a session ends after this long however much it is used                                                                          |
| `OWNLEDGER_SIGNIN_ATTEMPTS`      | `10`             | sign-ins, sign-ups and invitation answers one address may send in a row; then one every 30 seconds ([security.md](security.md)) |
| `OIDC_ISSUER_URI`                | empty = off      | issuer of an OpenID Connect provider (Authentik, Keycloak, Pocket ID); its discovery document is read at start                  |
| `OIDC_CLIENT_ID`                 | empty = off      | the client id registered at the provider                                                                                        |
| `OIDC_CLIENT_SECRET`             | empty            | the client secret; empty = a public client with PKCE only                                                                       |
| `OIDC_LABEL`                     | `Single sign-on` | text of the sign-in button                                                                                                      |

- The first account created on an instance is its administrator and always needs no invitation.
- **OIDC**: register `<your OwnLedger URL>/login/oauth2/code/oidc` as the redirect URI at the provider, with the
  scopes `openid profile email`. A provider's user gets an account on the first sign-in; an existing account
  with the same e-mail is linked only when the provider marks the e-mail as verified.
- **HTTPS**: behind a reverse proxy that sends `X-Forwarded-Proto: https`, the session cookie is
  `__Host-ownledger_session` and `Secure`. On plain HTTP (a home network) it is `ownledger_session`.
- **API tokens** are created in Settings → API tokens and sent as `Authorization: Bearer olt_…`.

## Documents and OCR

| Name                        | Default   | What                                                                     |
| --------------------------- | --------- | ------------------------------------------------------------------------ |
| `OWNLEDGER_MAX_UPLOAD_SIZE` | `50MB`    | the largest file one upload may carry                                    |
| `OWNLEDGER_OCR`             | `true`    | read photos and scanned PDF pages with Tesseract                         |
| `OWNLEDGER_OCR_LANGUAGES`   | `pol+eng` | Tesseract languages joined with `+`; the image has `pol` and `eng`       |
| `OWNLEDGER_OCR_MAX_PAGES`   | `20`      | scanned PDF pages read with OCR per document, from the first             |
| `OWNLEDGER_READING_THREADS` | `2`       | documents read at the same time; OCR takes one CPU core for each of them |

- A document is read in the background, with up to four attempts; one that still fails can be read again
  from its page. How it works: [ADR 0007](adr/0007-reading-documents.md).
- Running the jar without the image needs `tesseract` (5.x) with the chosen languages on the `PATH`.

## Details of documents (local AI)

| Name                   | Default       | What                                                                      |
| ---------------------- | ------------- | ------------------------------------------------------------------------- |
| `OLLAMA_URL`           | empty         | an Ollama server; empty means the rules alone read the details            |
| `OWNLEDGER_AI_MODEL`   | `qwen3-vl:4b` | the Ollama model; pull it first (`ollama pull qwen3-vl:4b`)               |
| `OWNLEDGER_AI_IMAGES`  | `true`        | send the first page of photos and scans too; needs a vision model         |
| `OWNLEDGER_AI_TIMEOUT` | `5m`          | how long one document may take the model before the rules' answer is kept |

- Without `OLLAMA_URL` everything works: the rules read the details and a person confirms them. With it, the
  model reads the text (and the picture) as well, and each field says which of them read it. Nothing is sent
  anywhere but the Ollama server you name. Models, hardware and accuracy: [extraction.md](extraction.md).
- The header shows whether the local AI answers and whether the model is pulled.

## Search by meaning

| Name                           | Default          | What                                                                 |
| ------------------------------ | ---------------- | -------------------------------------------------------------------- |
| `OWNLEDGER_AI_EMBEDDING_MODEL` | `embeddinggemma` | the embedding model on the same Ollama (`OLLAMA_URL`); pull it first |

- With `OLLAMA_URL` set, every document is embedded in the background (a few a minute) and **Search > Meaning**
  finds documents by what they are about, in Polish and English. Time words narrow the dates: "last spring",
  "zeszłej wiosny", "w marcu 2025", "in 2024", "last year" ([ADR 0011](adr/0011-exports-and-semantic-search.md)).
- Changing the model embeds every document again; until then the page says how many are still being prepared.
- `embeddinggemma` (300M parameters, about 600 MB) runs on a CPU; `nomic-embed-text` or `bge-m3` work too.

## Storage

| Name                      | Default        | What                                                                       |
| ------------------------- | -------------- | -------------------------------------------------------------------------- |
| `OWNLEDGER_STORAGE_TYPE`  | `filesystem`   | `filesystem` (the `data` volume, `/data/blobs`) or `s3`                    |
| `OWNLEDGER_STORAGE_PATH`  | `data/blobs`   | folder of the file system store when the jar runs without the image        |
| `OWNLEDGER_S3_ENDPOINT`   | empty = AWS S3 | URL of an S3-compatible store (MinIO, Garage, Backblaze B2, Cloudflare R2) |
| `OWNLEDGER_S3_REGION`     | `us-east-1`    | region of the bucket                                                       |
| `OWNLEDGER_S3_BUCKET`     | none           | the bucket, which must exist; required with `s3`                           |
| `OWNLEDGER_S3_ACCESS_KEY` | empty          | key id; empty = the AWS default credentials                                |
| `OWNLEDGER_S3_SECRET_KEY` | empty          | its secret                                                                 |
| `OWNLEDGER_S3_PATH_STYLE` | `true`         | `host/bucket/key` addresses, which most self-hosted stores need            |

- The key needs to read, write, list and delete objects in the bucket. Files are stored under
  `spaces/<space>/documents/<document>/`.
- Switching the store does not move existing files: copy the `data/blobs` folder into the bucket first (the
  paths are the object keys).

## Reminders

| Variable                   | Default                                    | What it does                                                  |
| -------------------------- | ------------------------------------------ | ------------------------------------------------------------- |
| `OWNLEDGER_APPRISE_URL`    | `http://apprise:8000` in compose, else off | the Apprise API that sends reminders; empty = nothing is sent |
| `OWNLEDGER_REMINDER_CHECK` | `5m`                                       | how often due reminders are looked for                        |

- Each person adds their own channels in **Settings > Reminders**: Telegram (bot token and chat id), Discord (a
  webhook), e-mail (an SMTP server), ntfy, or any [Apprise URL](https://github.com/caronc/apprise/wiki). "Test"
  sends a message at once and shows Apprise's answer.
- The reminder rules (time of day, time zone, days before, kinds, quiet hours) are per person; the delivery log
  under them shows what was sent, what will be tried again and what was given up after three attempts
  ([ADR 0010](adr/0010-warranties-and-reminders.md)).
- Apprise reaches the outside world: allow its container outbound traffic to the services you use.
