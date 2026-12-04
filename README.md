# GarageOS

**Vehicle Ownership, Compliance & Fleet Command Centre — Web & Windows Desktop (Vice City Edition)**

GarageOS is a full-stack automotive ownership and fleet management platform built over **a month of active engineering** for individual Indian vehicle owners, shared households, and small-to-mid-size fleet operators. It combines a **Java 21 + Spring Boot 3 Modular Monolith**, **PostgreSQL 16** with Flyway migrations, **S3-compatible private document storage**, a **React 19 + TypeScript + Three.js** responsive web interface, and a **Tauri 2 Windows desktop application (`.exe`)**.

> **Project Status & Timeline:** Built across **1 month** as a full-stack portfolio systems project and **still under active development**. Core multi-account RBAC, vehicle lifecycle, analytics, exports, document storage, authentication, Docker deployment, and the Windows `.exe` desktop client are implemented and runnable locally. Configurable external integrations (MSG91 SMS OTP, external AI LLM completions, external valuation feeds, and OEM `.glb` 3D assets) use clean gateway abstractions with safe local/heuristic fallbacks documented below.

---

## Windows Desktop Download (`v0.1.0`)

- **GitHub Releases:** [`GarageOS_0.1.0_x64-setup.exe` & `garageos.exe`](https://github.com/commitsfelonies/GarageOS/releases)
- Built with **Tauri 2** (`frontend/src-tauri/`) over Microsoft Edge WebView2 (`x64`).
- Start the Docker Compose backend (`docker compose -f infra/docker-compose.yml up -d`) before signing in, or configure any custom backend host via the in-app **Server URL** bar (`http://localhost:8080` by default). Note: local builds are unsigned (Windows SmartScreen may prompt on first launch). See [docs/DESKTOP.md](docs/DESKTOP.md) for full desktop setup and architecture.

---

## Visual Preview

| Vice City Edition Sign-In | Fleet & KPI Dashboard (Desktop) |
| :---: | :---: |
| ![GarageOS Sign-In](docs/screenshots/01-login-vice-city.png) | ![GarageOS Dashboard](docs/screenshots/02-dashboard-desktop.png) |

| Vehicle Profile & 3D Studio Fallback | Mobile Browser Layout (`390×844`) |
| :---: | :---: |
| ![Vehicle 3D Studio](docs/screenshots/03-vehicle-3d-studio.png) | ![Mobile Dashboard](docs/screenshots/04-mobile-dashboard.png) |

---

## Development Progress & Step-by-Step Build Summary

Every phase implemented across the month in this repository:

1. **Core Modular Monolith & Baseline Database (`V1` Migration):**
   - Scaffolded Spring Boot `3.4.2` + **Spring Modulith `1.3.2`** across clean bounded modules (`identity`, `garage`, `fuel`, `maintenance`, `compliance`, `expenses`, `documents`, `reminders`, `analytics`, `shared`), backed by PostgreSQL 16 (`V1__baseline_schema.sql`), `ShedLock` daily reminder scanning (`ReminderScannerJob`), and `event_publication` outbox tables.
   - Implemented Argon2id password hashing (`BouncyCastle`), short-lived HS256 JWT access tokens held strictly in client memory, SHA-256 hashed rotating `HttpOnly` (`SameSite=Strict`) refresh token families, and 5-role account RBAC (`OWNER`, `CO_OWNER`, `FLEET_ADMIN`, `DRIVER`, `VIEWER`) enforced with `@vehicleGuard`.
2. **Contextual Expenses, Compliance Directory & Verification Receipts (`V2`–`V3`):**
   - Added contextual category fields on `expense_entries` (`Insurance`, `PUC`, `FASTag/Tolls`, `Parking`, `Accessories`, etc.) and seeded `insurance_providers` + `compliance_verification_receipts` (`V2`, `V3`).
3. **Ownership Foundations (`V4` — Phase A):**
   - Added `vehicle_emergency_contacts` (RSA, towing, claims helplines, SOS notes), `component_inspection_logs`, `account_invitations`, `vehicle_member_shares`, and extended odometer anomaly tracking (`odometer_logs`) and document vault metadata.
4. **Fleet Intelligence, Trips & Valuations (`V5` — Phase B):**
   - Added `vehicle_trips` journey logging, `vehicle_valuations` depreciation/book-estimate history, fuel tank-to-tank efficiency trend analytics, and TCO aggregation.
5. **Consent Governance, FASTag Import & Reports (`V6` — Phase C):**
   - Added `consent_grants`, CSV FASTag toll expense ingestion (`FastagImportModal.tsx` & `ExpenseController`), provenance tracking, and CSV / Apache POI XLSX / OpenPDF fleet reports (`AnalyticsController`).
6. **OBD-II Telemetry, AI Assistant & Hardening (`V7` — Phase D):**
   - Added `obd_telemetry_snapshots` + built-in static DTC lookup (`DtcCatalog`), `assistant_consultations` (`AiAssistantGateway` OpenAI-compatible gateway + safety-first local heuristic fallback), JDBC `rate_limit_buckets` (`RateLimitFilter`), DPDP/GDPR account `.zip` export, account deletion (`DELETE /api/v1/auth/me`), and fail-fast `ProdSecurityValidator` + Prometheus/Actuator metrics.
7. **Indian Vehicle Catalogue, 3D Studio & Passwordless Auth (`V8`):**
   - Added `vehicle_catalogue_models` (19+ OEMs), `vehicle_3d_assets`, `missing_3d_model_requests`, deterministic local Indian VRN + State/RTO prefix identification (`CatalogueService`, cleanly isolated with no government VAHAN/Parivahan API dependencies), lazy-loaded React Three Fiber / Three.js 3D viewer (`Vehicle3DViewer.tsx`, `Vehicle3DCanvas.tsx`) with primary photo + procedural body-style 3D silhouette dual fallback.
   - Implemented FIDO2/WebAuthn passkeys (`webauthn4j-core`, `WebAuthnController`, `webauthnClient.ts`), Mobile SMS OTP (`Msg91SmsOtpGateway` + Mailpit `DevSmsOtpGateway` fallback), two-step email-verified mobile registration, and account recovery (`MobileAuthController`).
8. **Vice City Edition UI/UX Redesign (`frontend/src/`):**
   - Transformed the SPA into a Tailwind CSS v4 Vice City dark-glass automotive theme (`#09070F`, `#171027`, `#FF278B`, `#762BFF`, `#FF7847`, `#35D9E8`) with custom glowing branding, hero telemetry banner, interactive SVG fuel/expense/donut charts (`DashboardCharts.tsx`), and full CRUD workspaces.
9. **Mobile Browser Compatibility & Proxy Fix:**
   - Audited and optimized all routes across `320px`–`1280px` viewports (`viewport-fit=cover`, `100dvh`, `env(safe-area-inset-*)`, `16px` mobile input anti-zoom rule, touch chart tap targets, scrollable modals via `ModalPortal`, collapsible mobile search & bottom nav bar) plus Nginx `$http_host` / `X-Forwarded-Host` and Spring `server.forward-headers-strategy: framework` fixes resolving Mobile Safari LAN/proxy `403` CORS rejections and RustFS `S3_REGION=us-east-1` uploads.
10. **Windows Desktop Application (`frontend/src-tauri/` — Tauri 2):**
    - Packaged GarageOS as a Tauri 2 desktop `.exe` and NSIS installer (`com.garageos.desktop`) with custom Vice City icons, least-privilege capabilities, desktop keyboard shortcuts (`Ctrl+K`, `Alt+1`–`7`, `Escape`), Windows toast alerts (`tauri-plugin-notification`), validated `http(s)` external URL opening (`tauri-plugin-opener`), configurable Server URL with offline recovery banner (`BackendConnectionBar`), and native Rust `reqwest` cookie-jar HTTP transport (`desktop_http_request`).
11. **CI/CD & Repository Documentation:**
    - Added GitHub Actions workflows (`.github/workflows/backend-ci.yml`, `frontend-ci.yml`, `docker-build.yml`), Docker Compose local & prod stacks, backup/restore scripts, security policy, screenshots, and full architectural/API/database docs.

---

## Key Capabilities & Integration Boundaries

### Implemented Core Features
- **Vehicle Registry & Indian Onboarding:** Multi-vehicle profiles (`CAR`, `MOTORCYCLE`, `SCOOTER`, `EV`, `COMMERCIAL`), local Indian VRN validation & state/RTO prefix lookup, 19+ OEM catalogue, odometer jump/rollback anomaly detection, RSA/emergency contacts, sharing, driver assignments, and valuations.
- **3D Vehicle Studio:** Interactive Three.js studio (`360° Iso`, `Front`, `Side`, `Rear`, turntable spin, paint swatches) with exact `.glb` model support when present and explicit primary-photo + procedural body-style 3D silhouette fallbacks.
- **Fuel, Trips, Maintenance & OBD-II:** Fuel efficiency trends, trip logs, service history, component health inspections, OBD-II telemetry snapshot recording + DTC lookup, and Maintenance Assistant consultations.
- **Insurance, PUC, Expenses, Documents & Reminders:** Policy/PUC tracking, Indian insurer autocomplete, contextual expenses, FASTag CSV import, private S3 presigned document uploads/previews (RustFS locally), reminders + `ShedLock` daily scanner, and CSV/XLSX/OpenPDF/ZIP exports.
- **Security & Auth:** Argon2id passwords, memory-only JWT access tokens, rotating `HttpOnly` refresh cookies, WebAuthn passkeys, Mobile SMS OTP, and 5-role RBAC.

### Configurable & Scope-Bounded Features (Transparently Documented)
- **No VAHAN / Government Registry API:** Registration formatting and state/RTO prefix parsing are deterministic and offline; no external Parivahan/MoRTH government endpoints are called.
- **SMS OTP (`AUTH_OTP_PROVIDER`):** Defaults to `dev` locally (delivers codes to local Mailpit; blocked in `prod` by `ProdSecurityValidator`) and connects to the **MSG91 v5 OTP API** when `AUTH_OTP_PROVIDER=msg91` and DLT credentials are set.
- **AI Assistant & Market Valuations:** `AiAssistantGateway` calls an OpenAI-compatible URL when configured (`GARAGEOS_AI_API_URL`, `GARAGEOS_AI_API_KEY`) and falls back to a built-in deterministic heuristic engine otherwise; valuations track manual/dealer quotes alongside book estimates.
- **OBD-II & 3D `.glb` Assets:** OBD-II records adapter snapshots and decodes DTCs without live WebBluetooth pairing; OEM `.glb` binaries are not committed to Git, showcasing the photo + procedural 3D silhouette fallback out of the box.

---

## Technology Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React 19, TypeScript 5.7, Vite 7, Tailwind CSS v4, TanStack Query v5, React Router v7, Lucide Icons, Zod, Three.js, `@react-three/fiber`, `@react-three/drei` |
| **Desktop (Windows)** | Tauri 2 (`tauri`, `tauri-plugin-opener`, `tauri-plugin-notification`), Rust `reqwest` cookie-jar HTTP bridge, Microsoft Edge WebView2, NSIS (`x64`) |
| **Frontend Testing** | Vitest, ESLint, TypeScript (`tsc -b`), Playwright (Chromium & WebKit) |
| **Backend** | Java 21, Spring Boot 3.4.2, Spring Modulith 1.3.2, Spring Security, Spring Data JPA, Flyway (`V1`–`V8`), Spring Scheduling + ShedLock 6.3.0, SpringMail |
| **Security & Docs** | BouncyCastle Argon2id (`1.80`), JJWT (`0.12.6`), WebAuthn4J (`0.28.5.RELEASE`), Springdoc OpenAPI (`2.8.4`) |
| **Data, Storage & Exports** | PostgreSQL 16, AWS SDK v2 S3 (`2.30.18`) targeting RustFS/MinIO/S3, Apache POI (`5.3.0`), OpenPDF (`2.0.3`), Micrometer Prometheus |
| **Infrastructure & CI** | Docker, Docker Compose, Nginx (`1.27-alpine`), Mailpit (`v1.22`), GitHub Actions |

---

## Architecture & Documentation Links

- [Architecture Guide](docs/ARCHITECTURE.md) — Modular Monolith domains, Nginx proxy forwarding, S3 presigned document flow, React SPA
- [Database Schema & Migrations](docs/DATABASE.md) — PostgreSQL 16, Flyway `V1`–`V8` tables, ShedLock/outbox & backup scripts
- [REST API Reference](docs/API.md) — Base path `/api/v1`, Swagger UI (`/swagger-ui.html`), all `18` backend controllers
- [Security Architecture & Policy](SECURITY.md) — Token hygiene, RBAC guards, `ProdSecurityValidator`, DPDP export & erasure
- [Local Development & Testing Guide](docs/DEVELOPMENT.md) — Docker Compose, hybrid local dev, `mvn verify`, Vitest & Playwright
- [Windows Desktop Application Guide](docs/DESKTOP.md) — Tauri 2 build, installation, Server URL setup & desktop capabilities
- [Contributing Guidelines](CONTRIBUTING.md)

---

## Repository Layout

```text
GarageOS/
├── .github/workflows/       # Backend CI, Frontend CI, and Docker build workflows
├── backend/                 # Java 21 + Spring Boot 3.4 Modular Monolith & Flyway V1–V8
├── docs/
│   ├── screenshots/         # Genuine PNG captures (login, desktop, 3D studio, mobile)
│   ├── API.md
│   ├── ARCHITECTURE.md
│   ├── DATABASE.md
│   ├── DESKTOP.md
│   └── DEVELOPMENT.md
├── frontend/
│   ├── e2e/                 # Playwright desktop & mobile responsive E2E specs
│   ├── src/                 # React 19 SPA, API client, Three.js studio & Tauri bridge
│   └── src-tauri/           # Tauri 2 Rust host, capabilities, icons & NSIS config
├── infra/
│   ├── scripts/             # PostgreSQL + S3 backup/restore scripts & RUNBOOK.md
│   ├── .env.example
│   ├── docker-compose.yml
│   └── docker-compose.prod.yml
├── CONTRIBUTING.md
├── SECURITY.md
└── README.md
```

---

## Quick Start (Docker Compose)

### Prerequisites
- Docker Desktop / Docker Engine + Docker Compose v2
- *(Optional for local builds)* Java 21, Maven 3.9+, Node.js 22+, Rust/Cargo + MSVC Build Tools (for Tauri `.exe`)

### Launch Backend & Web UI

```bash
cp infra/.env.example infra/.env
docker compose -f infra/docker-compose.yml up -d --build
```

Local endpoints:
- **GarageOS Web App (Nginx):** `http://localhost:8080`
- **Backend API & Swagger UI:** `http://localhost:8081/swagger-ui.html`
- **OpenAPI 3.1 Spec:** `http://localhost:8081/v3/api-docs`
- **Mailpit UI (local email & dev OTPs):** `http://localhost:8025`
- **RustFS S3 Console:** `http://localhost:9001`

---

## GitHub Metadata

- **Repository Description:** `Full-stack Indian vehicle ownership, compliance, analytics, and fleet management platform built with React 19, TypeScript, Spring Boot 3 Modular Monolith, PostgreSQL, Three.js, Docker, and Tauri 2.`
- **Suggested Topics:** `java`, `spring-boot`, `spring-modulith`, `react`, `typescript`, `postgresql`, `docker`, `tauri`, `windows-desktop`, `fleet-management`, `webauthn`, `threejs`, `tailwindcss`, `portfolio-project`
