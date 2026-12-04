# Architecture Guide

GarageOS follows a **Modular Monolith** architecture on the backend paired with a responsive **React SPA** on the frontend, containerized behind Nginx and backed by PostgreSQL 16 and S3-compatible object storage.

---

## 1. High-Level Request Flow

```text
Browser / Mobile Web
   │  HTTPS or HTTP (:8080)
   ▼
Nginx (frontend container)
   ├── Static React + Three.js bundle (/usr/share/nginx/html)
   └── /api/* proxy ──(Host $http_host, X-Forwarded-Host, X-Forwarded-Proto)──▶ Spring Boot (:8080 internal / :8081 host)
                                                                                 ├── ForwardedHeaderFilter
                                                                                 ├── RateLimitFilter (PostgreSQL bucket)
                                                                                 ├── BearerTokenFilter (JWT auth)
                                                                                 ├── Spring Modulith Domains
                                                                                 ├── PostgreSQL 16 (Flyway + JPA)
                                                                                 └── RustFS / S3 Presigned URLs
```

---

## 2. Backend Modular Monolith (`backend/`)

Structured under `com.garageos` using **Spring Modulith 1.3.2**, where cross-module collaboration happens only through explicit top-level interfaces/types and Spring application events:

| Module | Responsibilities |
| :--- | :--- |
| `identity` | Users, accounts, memberships, invitations, Argon2id password auth, JWT issuance, refresh token rotation, WebAuthn passkeys (`webauthn4j`), MSG91/dev OTP, account recovery |
| `garage` | Vehicle profiles, odometer logs & rollback/jump anomaly flagging, driver assignments, vehicle sharing, emergency/RSA info, valuations |
| `catalogue` | Searchable Indian vehicle model catalogue, local deterministic VRN & state/RTO prefix parser, 3D GLB metadata & missing-model request queue |
| `fuel` | Fuel fill logs, tank-to-tank efficiency computation, mileage trends |
| `maintenance` | Maintenance records, component health scores, inspection logs |
| `compliance` | Insurance policies, PUC certificates, Indian insurer directory, verification receipts |
| `expenses` | Category-contextual expenses (`FUEL`, `MAINTENANCE`, `INSURANCE`, `TOLL`, etc.) & FASTag CSV import |
| `trips` | Journey/trip logging linked to vehicle odometer history |
| `obd` | Telemetry snapshots (`ELM327`, manual, etc.) & built-in DTC code lookup |
| `assistant` | Maintenance symptom consultation with OpenAI-compatible external gateway or heuristic fallback |
| `documents` | Private S3 presigned upload/download orchestration & document metadata |
| `reminders` | Mileage/date reminders & daily cron scanner (`ReminderScannerJob`) locked across instances via `ShedLock` |
| `analytics` | Account dashboard metrics, TCO, health score, fleet comparisons, CSV/XLSX/OpenPDF reports, DPDP ZIP archive export |
| `shared` | Security chain (`SecurityConfig`), forwarded-header/CORS/rate-limit filters, `ProdSecurityValidator`, global exception handler |

---

## 3. Frontend Architecture (`frontend/`)

- **Routing & Shell (`src/App.tsx`):** Protected workspace with collapsible desktop sidebar, responsive mobile drawer, `44px+` touch bottom navigation bar, mobile/desktop global search, and `env(safe-area-inset-*)` padding.
- **State & Networking (`src/api/client.ts`):** Fetch wrapper injecting in-memory bearer JWTs, deduplicating concurrent `/api/v1/auth/refresh` cookie refreshes, and normalizing backend RFC 7807 / plain-text errors.
- **3D Rendering (`Vehicle3DViewer.tsx` / `Vehicle3DCanvas.tsx`):** Code-split lazy-loaded React Three Fiber `<Canvas>` with GLB error boundary falling back cleanly from licensed OEM `.glb` -> primary photograph -> generic body-style procedural 3D silhouette.
- **Styling (`src/index.css`):** Tailwind CSS v4 with Vice City dark glass theme, mobile `16px` input anti-zoom rule (`< 768px`), and reduced-motion support.

---

## 4. Document Storage Flow

1. Frontend requests a presigned PUT URL via `POST /api/v1/vehicles/{vehicleId}/documents/upload-url`.
2. Browser uploads the file directly to S3 / RustFS (`S3_PUBLIC_ENDPOINT`).
3. Frontend confirms persistence via `POST /api/v1/vehicles/{vehicleId}/documents/{documentId}/confirm`.
4. Previews and downloads fetch time-limited presigned GET URLs (`GET .../download-url`) after `@vehicleGuard` RBAC verification.
