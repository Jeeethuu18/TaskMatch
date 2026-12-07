# TaskMatch

**Intelligent Workforce Management Platform for Recruitment, Task Assignment, Workload Balancing, and Team Formation**

TaskMatch is a full-stack web application built with **Java 21**, **Spring Boot 4.1.1**, **PostgreSQL 16**, **React 18**, **Vite**, **Tailwind CSS**, **Nginx**, and **Docker Compose**. It supports role-scoped workflows for `CANDIDATE`, `EMPLOYEE`, `HR`, `MANAGER`, and `ADMIN` users with deterministic, explainable matching and project ownership enforcement.

---

## Documentation Index

- [API Documentation](docs/API_DOCUMENTATION.md) — Complete REST endpoint, DTO, validation, role, and error contract reference.
- [Architecture Overview](docs/ARCHITECTURE.md) — Frontend/Nginx/backend layers, recommendation engine, Compose topology, and observability.
- [Security & Authentication](docs/SECURITY_AND_AUTHENTICATION.md) — JWT handling, BCrypt, RBAC, ownership checks, CORS, and production hardening gaps.
- [Database Documentation](docs/DATABASE.md) — PostgreSQL 16 schema, Flyway `V1`–`V3` migrations, role isolation, and backup/restore runbooks.
- [Testing Guide](docs/TESTING.md) — Backend Maven, Node integration, Vitest/MSW, Playwright E2E, cross-browser, and accessibility commands.
- [Stage 12.9.6 Documentation Report](docs/reports/stage_12_9_6_documentation_report.md) — Verification summary of this documentation baseline.

---

## Problem Statement & Implemented Capabilities

Engineering and recruitment teams often struggle to align hiring criteria, employee skill proficiency, task delivery deadlines, and team workload capacity in one system. TaskMatch provides unified, role-restricted tooling across five personas:

1. **Candidate (`CANDIDATE`):** Personal profile and canonical skill management (`1–5` proficiency), job browsing/filtering, self-service application submission and withdrawal, and ranked open-job recommendations (`70%` skill match + `30%` experience).
2. **Employee (`EMPLOYEE`):** Assigned project visibility, personal task tracking with progress (`0%–100%`) and status execution updates, personal workload capacity thresholds (`40h` default), overdue/due-soon task views, and task skill-match/suitability views.
3. **HR Specialist (`HR`):** Job vacancy CRUD and lifecycle management (`DRAFT` → `OPEN` → `CLOSED`), applicant review and status progression, ranked candidate recommendations (weighted baseline plus experimental cosine prototype comparison/evaluation), recommendation feedback history, and recruitment/workforce analytics.
4. **Manager (`MANAGER`):** Manager-scoped project and membership management, task creation/editing/skill requirements/assignment, employee-to-task recommendations (`70%` skill match + `30%` workload), team formation evaluation & composition optimization, delivery risk detection & remediation simulation, overload rebalancing, and skill coverage forecasting.
5. **Administrator (`ADMIN`):** System-wide read/manage visibility across operational endpoints, paginated user directory with search/filtering, role assignment changes, and reversible account activation/deactivation with self-lockout safeguards.

---

## Technology Stack

- **Backend:** Java `21` LTS (Eclipse Temurin), Spring Boot `4.1.1`, Spring Security (stateless JWT via `jjwt 0.12.6`), Spring Data JPA / Hibernate (`ddl-auto=validate`, `open-in-view=false`), Flyway `12.x`, HikariCP, Logback structured JSON logging.
- **Database:** PostgreSQL `16` (`postgres:16-alpine`), separated `taskmatch_migrator` (DDL) and `taskmatch_app` (DML) roles.
- **Frontend:** React `18`, React Router `6`, Vite `5`, Tailwind CSS `3`, centralized `fetch` API wrapper.
- **Infrastructure & Proxy:** Docker multi-stage builds (`maven:3.9-eclipse-temurin-21-alpine` → `eclipse-temurin:21-jre-alpine`, `node:22-alpine` → `nginx:alpine`), Nginx HTTP/1.1 reverse proxy with `keepalive 32`.
- **Quality & Testing:** JUnit 5, Mockito, MockMvc, Vitest, React Testing Library, MSW, Node integration script, Playwright (Chromium, Firefox, WebKit), `@axe-core/playwright`.

---

## Architecture Summary

```mermaid
flowchart LR
    Client["Browser"] -->|"HTTP :80"| Frontend["taskmatch-frontend (Nginx)"]
    Frontend -->|"/api/* (keepalive)"| Backend["taskmatch-backend (Spring Boot :8080)"]
    Backend -->|"JDBC / HikariCP"| Postgres["taskmatch-postgres (PostgreSQL 16 :5432)"]
    Postgres --- Volume[("taskmatch_postgres_data")]
```

- **Production Recommendation Engine:** Uses deterministic weighted scoring (`CANDIDATE_JOB_MATCH`: `70%` skills / `30%` experience; `EMPLOYEE_TASK_MATCH`: `70%` skills / `30%` workload). An experimental 5-dimensional cosine prototype (`CANDIDATE_JOB_KNN`) is exposed only on explicit evaluation/readiness endpoints and does not replace production ranking.

---

## Prerequisites

- **Docker Engine / Docker Desktop** with Docker Compose v2 (`docker compose`)
- **Java 21 JDK** (required to run Maven locally)
- **Node.js 22+** and **npm** (for frontend development, Vite builds, and Playwright)
- **PostgreSQL 16 client/container** (automated tests spin up disposable Postgres containers)

---

## Setup & Running Locally

### 1. Configure Environment Template (`.env`)
Copy `.env.example` to `.env` and populate private non-example secrets before running Docker Compose:

```cmd
copy .env.example .env
```

Never commit `.env`, database dumps, or private keys. Generate strong random secrets locally (for example, `>= 32` UTF-8 bytes / 256+ bits for `JWT_SECRET`). See [.env.example](.env.example) for all supported variables.

### 2. Docker Compose Setup (Recommended Local Stack)
`docker-compose.yml` builds the Spring Boot backend (`1024m` memory limit, `MaxRAMPercentage=60.0`), React/Nginx frontend (`128m` limit, host port `80`), and PostgreSQL `16` (`512m` limit, internal port `5432` only, persistent volume `taskmatch_postgres_data`):

```cmd
REM Validate Compose file interpolation without printing secrets
docker compose config --quiet

REM Build and start postgres -> backend (healthy) -> frontend (healthy)
docker compose up -d --build
```

Verify container health and backend readiness:
```cmd
docker compose ps
curl http://localhost/api/health/live
curl http://localhost/api/health/ready
```

Open the application in a browser at `http://localhost`.

**Safe shutdown (preserves `taskmatch_postgres_data`):**
```cmd
docker compose down
```

> **CRITICAL DATABASE SAFETY:** **NEVER run `docker compose down -v`.** Passing `-v` deletes the named persistent volume `taskmatch_postgres_data`.

### 3. Local Development Without Docker Proxy (Optional)
Run backend and Vite dev server separately against a PostgreSQL 16 instance:

```cmd
REM Backend (Windows CMD) — uses default profile unless SPRING_PROFILES_ACTIVE is set
set DB_URL=jdbc:postgresql://localhost:5432/taskmatch
set DB_USERNAME=postgres
set DB_PASSWORD=<your_local_db_password>
set JWT_SECRET=<at_least_32_byte_local_jwt_secret>
mvnw.cmd spring-boot:run
```

```cmd
REM Frontend Vite dev server (proxies /api to http://localhost:8080, port 5173)
cd frontend
npm.cmd ci
npm.cmd run dev
```

---

## Verification & Test Commands

See [docs/TESTING.md](docs/TESTING.md) for disposable test DB isolation and Playwright E2E steps.

```cmd
REM Backend tests against disposable PostgreSQL 16 on port 5433
set DB_URL=jdbc:postgresql://127.0.0.1:5433/taskmatch_test
set DB_USERNAME=postgres
set DB_PASSWORD=postgres
set SPRING_JPA_HIBERNATE_DDL_AUTO=validate
mvnw.cmd test -B

REM Frontend integration + Vitest suites + production Vite build
cd frontend
npm.cmd run test:all
npm.cmd run build
```

---

## Production Deployment Requirements & Known Limitations

The included `docker-compose.yml` configuration is hardened for reproducible local containerized operation (`SPRING_PROFILES_ACTIVE=prod`, `/api/test/*` disabled, non-root backend user, `no-new-privileges:true`, Nginx keepalive, separated DB roles), **not yet a complete public internet deployment**. Before public exposure:

1. **HTTPS / TLS & HSTS:** `frontend/nginx.conf` listens on HTTP port `80`. Place TLS `1.2/1.3` termination with automatic certificates, HTTP→HTTPS `301` redirect, `X-Forwarded-Proto https`, and `Strict-Transport-Security` at your edge proxy/load balancer.
2. **Registration Scope:** `POST /api/auth/register` currently rejects `ADMIN` while permitting `CANDIDATE`, `EMPLOYEE`, `HR`, and `MANAGER` (useful for demos/E2E, unsuitable for open public sign-up without restricting to `CANDIDATE` + admin provisioning).
3. **Authentication Rate Limiting:** Login and registration endpoints do not enforce application/proxy rate limiting or lockout; configure Nginx `limit_req_zone` behind trusted proxies and/or distributed throttling before public launch.
4. **PostgreSQL Production Hardening:** On production provisioning, enable DB `ssl=on`, WAL/PITR backups, `data_checksums`, and execute `REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM taskmatch_app;`.
5. **Automated Offsite Backups:** Scheduled offsite encrypted backups and restore drills should complement manual `pg_dump` snapshots (see [docs/DATABASE.md](docs/DATABASE.md)).
