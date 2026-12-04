# Local Development & Testing Guide

## Prerequisites
- **Docker Desktop / Docker Engine** with Docker Compose v2
- **Java 21 (JDK)** and **Maven 3.9+** *(for running backend outside Docker or running `mvn verify`)*
- **Node.js 22+** and **npm** *(for running frontend dev server, Vitest, or Playwright)*

---

## 1. Environment Setup

```bash
cp infra/.env.example infra/.env
```

Default values in `infra/.env.example` target the local Docker Compose services (`postgres`, `rustfs`, `mailpit`) with `AUTH_OTP_PROVIDER=dev` and `COOKIE_SECURE=false` for local HTTP development.

---

## 2. Full-Stack Docker Mode

```bash
docker compose -f infra/docker-compose.yml up -d --build
```

Service URLs:
- **App (Nginx + SPA + `/api` proxy):** `http://localhost:8080`
- **Backend Direct + Swagger UI:** `http://localhost:8081/swagger-ui.html`
- **Mailpit Inbox (emails & dev SMS OTPs):** `http://localhost:8025`
- **RustFS S3 Console:** `http://localhost:9001`

---

## 3. Hybrid Local Development (Hot Reload)

Start infrastructure dependencies in Docker:
```bash
docker compose -f infra/docker-compose.yml up -d postgres rustfs mailpit
```

Run the Spring Boot backend (`local` profile):
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Run the Vite frontend dev server (`http://localhost:5173`, proxying `/api` to port `8080`):
```bash
cd frontend
npm install
npm run dev
```
*(Note: Vite proxies `/api` to `http://localhost:8080` by default in `frontend/vite.config.ts`. Ensure your backend or Nginx listens there when using Vite dev mode.)*

---

## 4. Verification & Testing

### Backend (Unit, Spring Modulith & Testcontainers)
Requires Docker running for Testcontainers PostgreSQL integration suites:
```bash
cd backend
mvn test
# or full CI verification:
mvn -B verify
```

### Frontend (ESLint, Vitest, TypeScript + Vite Build)
```bash
cd frontend
npm run lint
npm test
npm run build
```

### End-to-End (Playwright)
With the Docker stack running at `http://localhost:8080`:
```bash
cd frontend
npx playwright install chromium webkit
npm run test:e2e
```

---

## 5. Recommended Git Milestone Initialization (When Ready)

If Git is not yet initialized locally, configure identity first and stage milestones cleanly rather than dumping temporary files:

```bash
git config --global user.name "Your Name"
git config --global user.email "you@example.com"
git init -b main
git status
```
