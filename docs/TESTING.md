# TaskMatch Testing Guide

Instructions and scope for all backend, frontend, end-to-end, responsive/cross-browser, accessibility, and production build verification suites.

## Table of Contents

1. [Test Architecture Overview](#1-test-architecture-overview)
2. [Backend Tests (Maven & Isolated PostgreSQL)](#2-backend-tests-maven--isolated-postgresql)
3. [Frontend Integration & Unit Tests](#3-frontend-integration--unit-tests)
4. [Playwright End-to-End, Cross-Browser & Accessibility Tests](#4-playwright-end-to-end-cross-browser--accessibility-tests)
5. [Production Build Verification](#5-production-build-verification)
6. [Accessibility Testing Scope & Caveats](#6-accessibility-testing-scope--caveats)
7. [Historical Verified Test Baselines](#7-historical-verified-test-baselines)

---

## 1. Test Architecture Overview

TaskMatch uses multi-layer automated testing:
- **Backend (`src/test/java`):** JUnit 5, Mockito, Spring Boot Test, MockMvc, Flyway, and PostgreSQL integration tests.
- **Frontend Node Integration (`frontend/test-auth-integration.mjs`):** Fast service/API contract and auth utility checks.
- **Frontend Unit & Component (`frontend/src/**/*.test.{js,jsx}`):** Vitest 2 + React Testing Library + `jsdom` + Mock Service Worker (`msw` in `src/test/mswServer.js`).
- **Browser End-to-End (`frontend/e2e/*.spec.js`):** Real Chromium, Firefox, and WebKit tests via Playwright against an isolated Docker Compose stack (`docker-compose.e2e.yml` on `tmpfs`).

---

## 2. Backend Tests (Maven & Isolated PostgreSQL)

Backend Spring Boot integration tests default to `jdbc:postgresql://localhost:5433/taskmatch_test` (`src/test/resources/application.properties`), keeping the persistent development volume untouched.

### Start a Disposable Test PostgreSQL Container (Windows CMD / PowerShell)
```cmd
docker run -d --name taskmatch-test-db -p 127.0.0.1:5433:5432 -e POSTGRES_DB=taskmatch_test -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres --tmpfs /var/lib/postgresql/data:rw postgres:16-alpine
```

### Run Backend Test Suite & Schema Validation
```cmd
set DB_URL=jdbc:postgresql://127.0.0.1:5433/taskmatch_test
set DB_USERNAME=postgres
set DB_PASSWORD=postgres
set SPRING_JPA_HIBERNATE_DDL_AUTO=validate
mvnw.cmd test -B
```

To build the executable Spring Boot JAR after running all tests:
```cmd
mvnw.cmd package -B
```

Clean up the disposable container afterwards:
```cmd
docker rm -f taskmatch-test-db
```

---

## 3. Frontend Integration & Unit Tests

All commands run from the `frontend/` directory (or via `--prefix frontend` from repo root):

| Script (`frontend/package.json`) | Command | Scope |
| :--- | :--- | :--- |
| Node API integration check | `npm.cmd run test:integration` | Runs `node test-auth-integration.mjs` (`34` scenarios covering roles, JWT client, services, and contracts) |
| Vitest unit & component tests | `npm.cmd run test:unit` | Runs `vitest run` (`18` test files covering guards, components, dashboards, and MSW HTTP integration in `ComponentApiIntegration.integration.test.jsx`) |
| Combined frontend checks | `npm.cmd run test:all` | Runs `test:integration` followed sequentially by `test:unit` |

---

## 4. Playwright End-to-End, Cross-Browser & Accessibility Tests

E2E tests target `http://127.0.0.1:18081` (`frontend/playwright.config.js`), automatically seeding `taskmatch_e2e` on `127.0.0.1:15432` via `frontend/e2e/globalSetup.js`.

### 1. Prepare Fresh Artifacts & Start Isolated E2E Stack
```cmd
mvnw.cmd -B -DskipTests package
cd frontend
set VITE_API_BASE_URL=/api
npx.cmd vite build --outDir dist-e2e
cd ..
docker compose -p taskmatch-e2e -f docker-compose.e2e.yml up -d --wait
```

### 2. Run Playwright Suites (from `frontend/`)
- **Core 5-Role & Security E2E (`chromium`):**
  ```cmd
  npx.cmd playwright test --project=chromium e2e/smoke.spec.js e2e/01-candidate.spec.js e2e/02-employee.spec.js e2e/03-hr.spec.js e2e/04-manager.spec.js e2e/05-admin.spec.js e2e/06-security-regression.spec.js
  ```
- **Responsive & Cross-Browser (`chromium`, `firefox`, `webkit`):**
  - `playwright.config.js` runs `07-responsive-public.spec.js` and `09-cross-browser.spec.js` across `chromium`, `firefox`, and `webkit`, and `08-responsive-roles.spec.js` on `chromium`.
  ```cmd
  npx.cmd playwright test e2e/07-responsive-public.spec.js e2e/08-responsive-roles.spec.js e2e/09-cross-browser.spec.js
  ```
- **Automated Accessibility Scan (`chromium` + `@axe-core/playwright`):**
  ```cmd
  npx.cmd playwright test --project=chromium e2e/10-accessibility.spec.js
  ```
- **Full Configured E2E Run:**
  ```cmd
  npm.cmd run test:e2e
  ```

### 3. Clean Up Isolated E2E Stack
```cmd
docker compose -p taskmatch-e2e -f docker-compose.e2e.yml down
```

---

## 5. Production Build Verification

- **Frontend Vite Bundle:**
  ```cmd
  cd frontend
  set VITE_API_BASE_URL=/api
  npm.cmd run build
  ```
  Produces `frontend/dist/` containing content-hashed `.js` and `.css` assets without source maps or server credentials.
- **Docker Multi-Stage Builds (Production Configs):**
  ```cmd
  docker compose -f docker-compose.yml config --quiet
  docker build -t taskmatch-backend:verify -f Dockerfile .
  docker build -t taskmatch-frontend:verify -f frontend/Dockerfile ./frontend
  ```

---

## 6. Accessibility Testing Scope & Caveats

- `frontend/e2e/10-accessibility.spec.js` uses `@axe-core/playwright` evaluating pages against automated WCAG 2.2 Level A/AA checks, plus keyboard navigation/focus checks in Playwright and React Testing Library.
- Automated scanning verifies programmatically detectable rules (landmarks, labels, contrast, ARIA attributes, heading structure) and **does not replace manual human evaluation or assistive-technology screen-reader testing (NVDA, JAWS, VoiceOver)**, nor should automated passes be interpreted as complete legal/WCAG compliance certification.

---

## 7. Historical Verified Test Baselines

The following results were recorded during completed audit runs against the workspace codebase (future modifications require re-running suites to verify):

- **Stage 12.9.5 (Backend + Core E2E + Frontend):**
  - Backend Maven (`mvnw.cmd package -B` with `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` on disposable `taskmatch_test`): `2,385` tests run, `0` failures, `0` errors, `0` skipped.
  - Frontend Node Integration (`npm run test:integration`): `34` scenarios passed.
  - Frontend Vitest (`npm run test:unit`): `18` test files, `76` tests passed.
  - Playwright Core Chromium (`smoke` + `01`–`06`): `9` tests passed.
- **Stages 12.8.5–12.8.7 (Responsive, Cross-Browser & Accessibility Audit):**
  - Full `07`–`10` Playwright responsive, Chromium/Firefox/WebKit, and axe-core accessibility regression suites ran and passed prior to Stage 12.9 backend/container configuration audits (not re-run after Stage 12.9.4–12.9.5 because React UI components and CSS did not change).

See also: [README.md](../README.md) | [DATABASE.md](DATABASE.md) | [API_DOCUMENTATION.md](API_DOCUMENTATION.md)
