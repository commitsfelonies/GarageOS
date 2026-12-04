# REST API Reference

- **Base Path:** `/api/v1`
- **Interactive Swagger UI (local backend):** `http://localhost:8081/swagger-ui.html`
- **OpenAPI 3.1 JSON Spec:** `http://localhost:8081/v3/api-docs`
- **Via Nginx Frontend Proxy:** `http://localhost:8080/api/v1/...`

---

## Authentication Requirements

- **Public Endpoints (`permitAll`):**
  - `GET /api/v1/health`, `/actuator/health/**`
  - `POST /api/v1/auth/{register,login,refresh,logout}`
  - `POST /api/v1/auth/mobile/{otp/send,otp/verify,register/**}`
  - `POST /api/v1/auth/recovery/**`
  - `POST /api/v1/auth/passkeys/login/**`
  - `GET /api/v1/catalogue/rto-prefix`
  - `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`
- **Protected Endpoints:** Require `Authorization: Bearer <accessToken>`. Refresh tokens travel solely via `HttpOnly` cookie (`garageos_refresh_token`) with `credentials: include`.

---

## Endpoint Modules Overview

| Controller | Base Route | Primary Endpoints |
| :--- | :--- | :--- |
| `HealthController` | `/api/v1/health` | `GET` service health |
| `AuthController` | `/api/v1/auth` | `POST /register`, `POST /login`, `POST /refresh`, `POST /logout`, `GET /me`, `DELETE /me` |
| `MobileAuthController` | `/api/v1/auth` | `POST /mobile/otp/{send,verify}`, `POST /mobile/register/{email-code,complete}`, `POST /mobile/link/{send,confirm}`, `POST /recovery/{initiate,confirm}` |
| `WebAuthnController` | `/api/v1/auth/passkeys` | `GET`, `POST /register/{options,finish}`, `DELETE /{passkeyId}`, `POST /login/{options,finish}` |
| `AccountController` | `/api/v1/accounts` | `GET`/`POST` accounts, members CRUD, invitations, `POST /invitations/{token}/accept`, activity feed |
| `CatalogueController` | `/api/v1/catalogue` | `GET /models`, `GET /models/{id}`, `GET /manufacturers`, `GET /rto-prefix`, `POST /models`, `POST /assets`, `GET`/`POST /missing-models` |
| `VehicleController` | `/api/v1/vehicles` | CRUD vehicles, odometer logs & corrections, emergency info, vehicle shares, valuations, driver assignments |
| `FuelController` | `/api/v1/vehicles/{vehicleId}/fuel-logs` | `GET`, `GET /trends`, `POST`, `PATCH /{logId}`, `DELETE /{logId}` |
| `MaintenanceController` | `/api/v1/vehicles/{vehicleId}` | Maintenance records CRUD, component health CRUD, component inspection logs |
| `ComplianceController` & `ComplianceDirectoryController` | `/api/v1/vehicles/{vehicleId}` & `/api/v1/compliance` | Insurance policies CRUD, PUC certificates CRUD, `GET /insurers` |
| `DocumentController` | `/api/v1/vehicles/{vehicleId}/documents` | `GET`, `POST /upload-url`, `PATCH /{docId}`, `POST /{docId}/confirm`, `GET /{docId}/download-url`, `DELETE /{docId}` |
| `ExpenseController` | `/api/v1` | Vehicle expenses CRUD, `POST /vehicles/{id}/expenses/import-fastag`, `GET /accounts/{id}/expenses/summary` |
| `TripController` | `/api/v1/vehicles/{vehicleId}/trips` | `GET`, `POST`, `DELETE /{tripId}` |
| `ObdController` | `/api/v1` | `GET`/`POST`/`DELETE /vehicles/{id}/obd-telemetry`, `GET /obd/dtc-lookup` |
| `ReminderController` | `/api/v1` | `GET`/`POST /vehicles/{id}/reminders`, `PATCH /reminders/{id}`, `GET /accounts/{id}/reminders/upcoming` |
| `AnalyticsController` | `/api/v1/analytics` | `GET /dashboard`, `GET /vehicles/{id}/{tco,health-score}`, `GET /vehicles/compare`, CSV/XLSX/PDF exports, DPDP ZIP export |
| `AssistantController` | `/api/v1/vehicles/{vehicleId}/assistant` | `GET /history`, `POST /consult` |
