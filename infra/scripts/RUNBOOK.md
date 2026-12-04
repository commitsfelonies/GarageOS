# GarageOS Production Operations, Backups & Observability Runbook

## 1. Automated Backups & Restore Drills

- **Linux/macOS (`cron` / CI):**
  ```bash
  ./infra/scripts/backup.sh
  ```
- **Windows PowerShell:**
  ```powershell
  .\infra\scripts\backup.ps1
  ```
- **Restore Drill:**
  ```bash
  ./infra/scripts/restore.sh ./backups/<timestamp>
  docker compose -f infra/docker-compose.yml restart backend
  ```

## 2. Production Startup Hardening (`prod` profile)

`ProdSecurityValidator` fails startup immediately if:
- `JWT_SECRET` contains `dev-only-change-me` or is shorter than 64 characters.
- `COOKIE_SECURE` is `false`.
- `CORS_ALLOWED_ORIGINS` is empty or contains `*`.

Structured JSON logging activates automatically under `SPRING_PROFILES_ACTIVE=prod` via `logback-spring.xml`.

## 3. Metrics & Health Probes

- Readiness/Liveness: `/actuator/health`
- Prometheus scrape metrics: `/actuator/prometheus` (authenticated via bearer JWT or restricted internal scrape network rule)
