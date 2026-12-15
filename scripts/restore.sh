#!/bin/sh
# Restores an archive of scripts/backup.sh into an OwnLedger instance started with docker-compose.yml. Everything
# the instance holds now is replaced: the database is dropped and created again, the `data` volume emptied.
#
#   sh scripts/restore.sh backups/ownledger-backup-20261215-120000.tar.gz [--yes]
#
# It stops the app, restores, and starts it again; migrations bring an older backup up to the running version.
# A backup is never restored into an older version than the one that made it. docs/deployment.md.
# OWNLEDGER_COMPOSE overrides the compose command (default `docker compose`), e.g. to add `-p <project>`.
set -eu
# Git Bash on Windows would turn container paths such as /data into Windows paths.
export MSYS_NO_PATHCONV=1

compose=${OWNLEDGER_COMPOSE:-docker compose}
archive=${1:-}
if [ -z "$archive" ] || [ ! -f "$archive" ]; then
  echo "usage: sh scripts/restore.sh <ownledger-backup-...tar.gz> [--yes]" >&2
  exit 2
fi
if [ "${2:-}" != "--yes" ]; then
  printf 'This replaces every document, item and account of this instance with the backup. Type "restore": '
  read -r answer
  [ "$answer" = "restore" ] || { echo "restore: nothing changed"; exit 1; }
fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
tar -C "$work" -xzf - < "$archive"
for file in manifest.txt database.dump data.tar; do
  [ -f "$work/$file" ] || { echo "restore: $archive is not an OwnLedger backup (no $file)" >&2; exit 1; }
done
sed -n 's/^/restore: /p' "$work/manifest.txt"

echo "restore: stopping the app"
$compose stop app
$compose up -d --wait postgres

echo "restore: database"
$compose exec -T postgres sh -c '
  set -e
  dropdb -U "$POSTGRES_USER" --if-exists --force "$POSTGRES_DB"
  createdb -U "$POSTGRES_USER" "$POSTGRES_DB"
  pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --no-owner --exit-on-error
' < "$work/database.dump"

if [ -s "$work/data.tar" ]; then
  echo "restore: files"
  $compose run --rm --no-deps -T --entrypoint sh app -c 'find /data -mindepth 1 -delete && tar -C /data -xf -' \
    < "$work/data.tar"
fi

echo "restore: starting the app"
$compose up -d --wait app
echo "restore: done"
