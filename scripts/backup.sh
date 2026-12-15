#!/bin/sh
# Backs up an OwnLedger instance started with docker-compose.yml: the database (pg_dump, custom format) and the
# files in the `data` volume, into one archive. Run it next to docker-compose.yml while the stack is up:
#
#   sh scripts/backup.sh [folder]        # writes <folder>/ownledger-backup-<date>-<time>.tar.gz (default: backups)
#
# The database password is not in the archive: a restore keeps the one of the instance it runs on. With S3
# storage the files live in the bucket; back that up with your provider's tools. docs/deployment.md.
# OWNLEDGER_COMPOSE overrides the compose command (default `docker compose`), e.g. to add `-p <project>`.
set -eu
# Git Bash on Windows would turn container paths such as /data into Windows paths.
export MSYS_NO_PATHCONV=1

compose=${OWNLEDGER_COMPOSE:-docker compose}
target=${1:-backups}
stamp=$(date -u +%Y%m%d-%H%M%S)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

if ! $compose exec -T postgres true 2>/dev/null; then
  echo "backup: the postgres service is not running; start the stack with 'docker compose up -d'" >&2
  exit 1
fi

echo "backup: database"
$compose exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --no-owner' \
  > "$work/database.dump"

storage=$($compose exec -T app sh -c 'printf %s "${OWNLEDGER_STORAGE_TYPE:-filesystem}"' 2>/dev/null || echo filesystem)
if [ "$storage" = "s3" ]; then
  echo "backup: files are in S3 storage and are not part of this archive" >&2
  : > "$work/data.tar"
else
  echo "backup: files"
  if $compose exec -T app true 2>/dev/null; then
    $compose exec -T app tar -C /data -cf - . > "$work/data.tar"
  else
    $compose run --rm --no-deps -T --entrypoint tar app -C /data -cf - . > "$work/data.tar"
  fi
fi

{
  echo "OwnLedger backup"
  echo "created: $(date -u +%Y-%m-%dT%H:%M:%SZ)"
  echo "storage: $storage"
  echo "image: $($compose ps --format '{{.Image}}' app 2>/dev/null | head -n 1)"
} > "$work/manifest.txt"

mkdir -p "$target"
archive="$target/ownledger-backup-$stamp.tar.gz"
tar -C "$work" -czf - manifest.txt database.dump data.tar > "$archive"
echo "backup: wrote $archive"
