# Contributing to GarageOS

Thank you for checking out GarageOS. Because this is a portfolio and learning project, contributions, bug reports, documentation fixes, and refactoring suggestions are welcome.

## Development Workflow

1. Create a focused branch from `main` (for example, `feat/fuel-chart-export` or `fix/safari-modal-scroll`).
2. Keep changes scoped to the relevant Spring Modulith module or React feature folder.
3. Preserve existing module boundaries (`package-info` / Modulith internal package isolation) and never log secrets or store JWTs in Web Storage.
4. Run the verification suites locally before opening a pull request.

## Required Local Checks

### Backend (`backend/`)
```bash
cd backend
mvn -B verify
```
Runs JUnit unit tests, Spring Modulith module verification, and Testcontainers PostgreSQL integration tests (requires Docker).

### Frontend (`frontend/`)
```bash
cd frontend
npm install
npm run lint
npm test
npm run build
```

## Pull Request Checklist
- Documentation updated if endpoints, environment variables, or schema migrations changed.
- New backend schema changes added strictly as sequential Flyway migrations (`V9__...sql`) without editing already-applied migrations.
- No `.env` files, build artifacts (`target/`, `dist/`, `build/`), or sensitive test fixtures included in commits.
- Screenshots added or updated in `docs/screenshots/` using synthetic demo data only when UI flows change materially.
