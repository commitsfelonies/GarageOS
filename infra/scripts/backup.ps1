param(
    [string]$BackupRoot = ".\backups",
    [string]$PgContainer = "garageos-postgres",
    [string]$PgUser = "garageos",
    [string]$PgDb = "garageos",
    [string]$S3Container = "garageos-s3"
)

$ErrorActionPreference = "Stop"
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$targetDir = Join-Path $BackupRoot $timestamp
New-Item -ItemType Directory -Path $targetDir -Force | Out-Null

Write-Host "[GarageOS] Dumping PostgreSQL database ($PgDb)..."
$dumpPath = Join-Path $targetDir "postgres.dump"
cmd /c "docker exec $PgContainer pg_dump -U $PgUser -d $PgDb -Fc > `"$dumpPath`""

Write-Host "[GarageOS] Archiving S3/RustFS object storage data volume..."
docker cp "${S3Container}:/data" (Join-Path $targetDir "s3-data")

Get-FileHash $dumpPath -Algorithm SHA256 | Format-List | Out-File (Join-Path $targetDir "SHA256SUMS.txt")
Write-Host "[GarageOS] Backup complete: $targetDir"
