# Database Guide

GarageOS uses **PostgreSQL 16** with **Flyway** schema migrations (`hibernate.ddl-auto: validate` in `application.yml`). All schema evolution is append-only under `backend/src/main/resources/db/migration/`.

---

## Migration History (`V1`–`V8`)

| Version | Migration File | Summary of Schema Changes |
| :--- | :--- | :--- |
| `V1` | `V1__baseline_schema.sql` | Core tables: `users`, `accounts`, `account_memberships`, `refresh_tokens`, `vehicles`, `vehicle_assignments`, `odometer_logs`, `vehicle_documents`, `fuel_logs`, `maintenance_records`, `component_health_records`, `insurance_policies`, `puc_certificates`, `expense_entries`, `maintenance_reminders`, `audit_logs`, `shedlock`, `event_publication` |
| `V2` | `V2__contextual_expense_categories.sql` | Adds contextual metadata columns to `expense_entries` for tailored automotive spend categories |
| `V3` | `V3__compliance_insurer_directory_and_lookup.sql` | Adds `insurance_providers` directory table and `compliance_verification_receipts` |
| `V4` | `V4__phase_a_ownership_foundations.sql` | Extends `vehicle_documents`, `odometer_logs`, and `component_health_records`; creates `vehicle_emergency_contacts`, `component_inspection_logs`, `account_invitations`, `vehicle_member_shares` |
| `V5` | `V5__phase_b_intelligence_trips_valuations.sql` | Creates `vehicle_valuations`, `vehicle_trips`; adds provenance/anomaly fields on `odometer_logs` and `expense_entries` |
| `V6` | `V6__phase_c_consent_fastag_and_provenance.sql` | Creates `consent_grants`; extends `expense_entries`, `insurance_policies`, `puc_certificates`, and `vehicle_assignments` |
| `V7` | `V7__phase_d_obd_assistant_ratelimit_and_valuation.sql` | Creates `obd_telemetry_snapshots`, `assistant_consultations`, and `rate_limit_buckets` |
| `V8` | `V8__catalogue_3d_and_passwordless_auth.sql` | Extends `users` & `vehicles`; creates `mobile_otp_challenges`, `email_verification_tokens`, `webauthn_credentials`, `webauthn_challenges`, `vehicle_catalogue_models`, `vehicle_3d_assets`, `missing_3d_model_requests` |

---

## Concurrency & Infrastructure Tables
- **`shedlock`**: Ensures scheduled reminder scans (`ReminderScannerJob`) execute once across replicated backend instances.
- **`event_publication`**: Spring Modulith persistent transactional outbox table.
- **`rate_limit_buckets`**: JDBC-backed sliding/fixed window rate-limit store so multiple backend replicas share rate-limit state without Redis.

---

## Backups & Restore Drills

Operational scripts live in `infra/scripts/` (documented in [infra/scripts/RUNBOOK.md](../infra/scripts/RUNBOOK.md)):
- **Create Backup (Linux/macOS):** `./infra/scripts/backup.sh`
- **Create Backup (Windows):** `.\infra\scripts\backup.ps1`
- **Restore Backup:** `./infra/scripts/restore.sh ./backups/<timestamp>`

Backups dump PostgreSQL in custom `pg_dump -Fc` format, archive the S3/RustFS `/data` volume, and write `SHA256SUMS`. Always keep generated backups outside Git (ignored via `.gitignore`).
