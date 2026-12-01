#!/bin/sh
# Restore an AaharNest backup created by backup.sh.
# Usage: restore.sh /var/backups/aaharnest/<TIMESTAMP>
# Restores INTO the configured database WITHOUT --drop: existing documents with the same
# _id are kept (mongorestore skips duplicates). For a full point-in-time restore into an
# empty database, create a new DB_NAME first (see DEPLOYMENT.md §Backups).
set -eu
SRC="$1"
ENV_FILE="${AAHARNEST_ENV:-/home/aaharnest/app/backend/.env}"
MONGO_URL=$(grep -E '^MONGO_URL=' "$ENV_FILE" | cut -d= -f2- | tr -d '"')
STORAGE_ROOT=$(grep -E '^STORAGE_LOCAL_ROOT=' "$ENV_FILE" | cut -d= -f2- | tr -d '"' || true)
STORAGE_ROOT="${STORAGE_ROOT:-/var/lib/aaharnest/storage}"
ARCHIVE=$(ls "$SRC"/mongo-*.archive.gz | head -1)
mongorestore --uri="$MONGO_URL" --gzip --archive="$ARCHIVE"
if [ -f "$SRC/storage.tar.gz" ]; then
  mkdir -p "$STORAGE_ROOT"
  tar -C "$STORAGE_ROOT" --skip-old-files -xzf "$SRC/storage.tar.gz"
fi
echo "restore finished from $SRC"
