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

Settings for authentication, storage, OCR, the LLM and notifications are added here with the milestone that
reads them ([status.md](status.md)).
