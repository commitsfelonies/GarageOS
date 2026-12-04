# Security Policy & Architecture

GarageOS is built with defense-in-depth defaults for portfolio and learning demonstration.

## Authentication & Session Design
- **Password Hashing:** Argon2id via BouncyCastle (`Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`).
- **Access Tokens:** Short-lived HS256 JWTs (`15` minutes default) stored **exclusively in React module memory** (`frontend/src/api/client.ts`)—never in `localStorage` or `sessionStorage`.
- **Refresh Tokens:** Opaque random tokens hashed with SHA-256 at rest in `refresh_tokens`, rotated on every `/api/v1/auth/refresh` call inside tracked token families, and delivered via `HttpOnly`, `SameSite=Strict` cookies (`COOKIE_SECURE=true` enforced in `prod`).
- **Passwordless Passkeys:** FIDO2 / WebAuthn registration and assertion verified server-side via `webauthn4j-core` (`challenge-ttl-seconds` default `300`). Browsers enforce `https://` (or `localhost`) as a secure context for WebAuthn prompts.
- **Mobile SMS OTP & Account Recovery:** OTP challenges use configurable expiry (`300s`), resend cooldown (`30s`), and max failed verification attempts (`5`). Controlled new-mobile registration requires separate verified email confirmation before creating an account.

## Authorization & Data Isolation
- **Account-Scoped RBAC (`AccountRole`):** `OWNER`, `CO_OWNER`, `FLEET_ADMIN`, `DRIVER`, and `VIEWER`.
- **Object-Level Guards (`@vehicleGuard`):** Every vehicle sub-resource (fuel, maintenance, compliance, documents, expenses, trips, OBD-II, assistant, reminders) enforces both authenticated account membership and required access tier (`READ`, `WRITE`, `ADMIN`).
- **Rate Limiting:** JDBC-backed `RateLimitFilter` (`60` requests/minute default per client).

## Production Startup Validation (`prod` profile)
`ProdSecurityValidator` aborts application startup under `SPRING_PROFILES_ACTIVE=prod` if:
- `JWT_SECRET` is under `64` characters or retains the `dev-only-change-me` placeholder.
- `COOKIE_SECURE` is `false`.
- `CORS_ALLOWED_ORIGINS` is empty or contains wildcard `*`.
- `AUTH_OTP_PROVIDER` is `dev`, or `msg91` is active without `MSG91_AUTH_KEY` and `MSG91_TEMPLATE_ID`.

## Document & Privacy Controls
- Uploaded files use short-lived S3 presigned upload/download URLs (`S3ObjectStorageAdapter`), keeping private documents out of Nginx public static roots.
- Account owners/admins can export portable user/fleet archives (`GET /api/v1/analytics/accounts/{accountId}/export.zip`) or permanently erase sole-owner user accounts (`DELETE /api/v1/auth/me`).

## Repository Secret Hygiene
- Never commit `.env`, `infra/.env`, API keys (`MSG91_AUTH_KEY`, `GARAGEOS_AI_API_KEY`, `S3_SECRET_KEY`), private keys, or database dumps.
- Use placeholder templates in `infra/.env.example`.
- If you accidentally test with real credentials locally, rotate them immediately before committing or pushing.
