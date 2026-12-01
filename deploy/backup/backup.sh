#!/bin/sh
# Nightly AaharNest backup: MongoDB dump + uploaded files + backend .env (encrypted is better — see DEPLOYMENT.md).
# Keeps 14 days locally. Copy BACKUP_DIR off the server (rclone/rsync) for real disaster recovery.
set -eu
BACKUP_DIR="${BACKUP_DIR:-/var/backups/aaharnest}"
ENV_FILE="${AAHARNEST_ENV:-/home/aaharnest/app/backend/.env}"
STORAGE_ROOT=$(grep -E '^STORAGE_LOCAL_ROOT=' "$ENV_FILE" | cut -d= -f2- | tr -d '"' || true)
STORAGE_ROOT="${STORAGE_ROOT:-/var/lib/aaharnest/storage}"
MONGO_URL=$(grep -E '^MONGO_URL=' "$ENV_FILE" | cut -d= -f2- | tr -d '"')
DB_NAME=$(grep -E '^DB_NAME=' "$ENV_FILE" | cut -d= -f2- | tr -d '"')
TS=$(date -u +%Y%m%dT%H%M%SZ)
DEST="$BACKUP_DIR/$TS"
umask 077
mkdir -p "$DEST"
mongodump --uri="$MONGO_URL" --db="$DB_NAME" --gzip --archive="$DEST/mongo-$DB_NAME.archive.gz"
[ -d "$STORAGE_ROOT" ] && tar -C "$STORAGE_ROOT" -czf "$DEST/storage.tar.gz" .
cp "$ENV_FILE" "$DEST/backend.env"
find "$BACKUP_DIR" -mindepth 1 -maxdepth 1 -type d -mtime +14 -exec rm -rf {} +
echo "backup ok: $DEST"
