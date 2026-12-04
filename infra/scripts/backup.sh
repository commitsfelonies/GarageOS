#!/usr/bin/env bash
set -euo pipefail

BACKUP_ROOT="${BACKUP_ROOT:-./backups}"
TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
TARGET_DIR="${BACKUP_ROOT}/${TIMESTAMP}"
mkdir -p "${TARGET_DIR}"

PG_CONTAINER="${PG_CONTAINER:-garageos-postgres}"
PG_USER="${POSTGRES_USER:-garageos}"
PG_DB="${POSTGRES_DB:-garageos}"
S3_CONTAINER="${S3_CONTAINER:-garageos-s3}"

echo "[GarageOS] Dumping PostgreSQL database (${PG_DB})..."
docker exec "${PG_CONTAINER}" pg_dump -U "${PG_USER}" -d "${PG_DB}" -Fc > "${TARGET_DIR}/postgres.dump"

echo "[GarageOS] Archiving S3/RustFS object storage data volume..."
docker cp "${S3_CONTAINER}:/data" "${TARGET_DIR}/s3-data"

sha256sum "${TARGET_DIR}/postgres.dump" > "${TARGET_DIR}/SHA256SUMS"
echo "[GarageOS] Backup complete: ${TARGET_DIR}"
