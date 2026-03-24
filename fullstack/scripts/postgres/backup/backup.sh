#!/bin/sh
set -eu

BACKUP_DIR="/backups"
DB_HOST="${POSTGRES_HOST:-postgres}"
DB_PORT="${POSTGRES_PORT:-5432}"
DB_NAME="${POSTGRES_DB:-busnexus}"
DB_USER="${POSTGRES_USER:-busnexus}"

MAX_RETRIES="${DB_READY_RETRIES:-30}"
RETRY_INTERVAL_SECONDS="${DB_READY_RETRY_INTERVAL_SECONDS:-2}"

retry_count=0
until pg_isready --host="${DB_HOST}" --port="${DB_PORT}" --username="${DB_USER}" >/dev/null 2>&1; do
  retry_count=$((retry_count + 1))
  if [ "${retry_count}" -ge "${MAX_RETRIES}" ]; then
    echo "PostgreSQL not ready after ${MAX_RETRIES} retries. Skipping this backup cycle."
    exit 0
  fi
  sleep "${RETRY_INTERVAL_SECONDS}"
done

mkdir -p "${BACKUP_DIR}"
TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
BACKUP_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.sql"

PGPASSWORD="${POSTGRES_PASSWORD}" pg_dump \
  --host="${DB_HOST}" \
  --port="${DB_PORT}" \
  --username="${DB_USER}" \
  --format=plain \
  --clean \
  --if-exists \
  --no-owner \
  --no-privileges \
  "${DB_NAME}" > "${BACKUP_FILE}"

find "${BACKUP_DIR}" -type f -name "${DB_NAME}_*.sql" -mtime +7 -delete
echo "Backup created: ${BACKUP_FILE}"
