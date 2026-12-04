#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 1 ]; then
    echo "Usage: $0 <backup-directory>"
    exit 1
fi

BACKUP_DIR="$1"
PG_CONTAINER="${PG_CONTAINER:-garageos-postgres}"
PG_USER="${POSTGRES_USER:-garageos}"
PG_DB="${POSTGRES_DB:-garageos}"
S3_CONTAINER="${S3_CONTAINER:-garageos-s3}"

if [ ! -f "${BACKUP_DIR}/postgres.dump" ]; then
    echo "Missing ${BACKUP_DIR}/postgres.dump"
    exit 1
fi

echo "[GarageOS] Restoring PostgreSQL dump from ${BACKUP_DIR}/postgres.dump..."
docker exec -i "${PG_CONTAINER}" pg_restore -U "${PG_USER}" -d "${PG_DB}" --clean --if-exists < "${BACKUP_DIR}/postgres.dump"

if [ -d "${BACKUP_DIR}/s3-data" ]; then
    echo "[GarageOS] Restoring S3/RustFS data..."
    docker cp "${BACKUP_DIR}/s3-data/." "${S3_CONTAINER}:/data/"
fi

echo "[GarageOS] Restore completed. Restart backend container to refresh pooled connections."
