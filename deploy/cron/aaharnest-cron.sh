#!/bin/sh
# Dispatch one AaharNest scheduled job to the local API (replaces Emergent webhook-cron).
# Usage: aaharnest-cron.sh <job>   job = seo-monitor | seo-sync | geo-perplexity | payments-expire
# Reads WEBHOOK_CRON_SECRET from the backend .env. Each run carries a unique X-Webhook-Id so
# the API's idempotency guard (cron_runs collection) never executes a run twice.
set -eu
JOB="$1"
ENV_FILE="${AAHARNEST_ENV:-/home/aaharnest/app/backend/.env}"
API="${AAHARNEST_API:-http://127.0.0.1:8001}"
SECRET=$(grep -E '^WEBHOOK_CRON_SECRET=' "$ENV_FILE" | head -1 | cut -d= -f2- | tr -d '"' | tr -d "'")
[ -n "$SECRET" ] || { echo "WEBHOOK_CRON_SECRET missing" >&2; exit 1; }
RUN_ID="$JOB-$(date -u +%Y%m%dT%H%M)"
curl -fsS -m 30 -X POST "$API/api/cron/$JOB" \
  -H "Authorization: Bearer $SECRET" -H "X-Webhook-Id: $RUN_ID" \
  -H "Content-Type: application/json" -d "{\"run_id\":\"$RUN_ID\"}" >/dev/null
