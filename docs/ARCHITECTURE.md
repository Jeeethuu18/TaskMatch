# TaskMatch Architecture Documentation

System architecture overview covering the React/Vite SPA, Nginx reverse proxy, Spring Boot backend layers, recommendation engine, PostgreSQL/Flyway persistence, Docker Compose topology, and observability.

## Table of Contents

1. [High-Level System Topology](#1-high-level-system-topology)
2. [Frontend Architecture & Nginx Reverse Proxy](#2-frontend-architecture--nginx-reverse-proxy)
3. [Backend Layered Architecture](#3-backend-layered-architecture)
4. [Authentication & Authorization Request Flow](#4-authentication--authorization-request-flow)
5. [Recommendation Engine & Workforce Intelligence](#5-recommendation-engine--workforce-intelligence)
6. [Persistence & Schema Management](#6-persistence--schema-management)
7. [Docker Compose Topology & Security Boundaries](#7-docker-compose-topology--security-boundaries)
8. [Health Checks, Shutdown & Observability](#8-health-checks-shutdown--observability)

---

## 1. High-Level System Topology

```mermaid
flowchart LR
    Browser["Browser Client (React 18 SPA)"] -->|"HTTP :80"| Nginx["taskmatch-frontend (Nginx Alpine)"]
    Nginx -->|"Static /assets & SPA fallback"| StaticFiles["/usr/share/nginx/html"]
    Nginx -->|"Proxy /api/* (HTTP/1.1 keepalive 32)"| Backend["taskmatch-backend (Spring Boot 4.1.1 / Java 21 :8080)"]
    Backend -->|"HikariCP + JDBC (taskmatch_app / taskmatch_migrator)"| Postgres["taskmatch-postgres (PostgreSQL 16 :5432)"]
    Postgres --- Volume[("taskmatch_postgres_data")]
```

Only port `80` (`frontend`) is published to the host in `docker-compose.yml`. Backend port `8080` and PostgreSQL port `5432` are reachable only inside `taskmatch-network`.

---

## 2. Frontend Architecture & Nginx Reverse Proxy

- **React 18 + Vite 5 (`frontend/src/`):**
  - **Routing (`App.jsx`):** Public routes (`/`, `/login`, `/register`) inside `PublicLayout`; authenticated workspace routes inside `ProtectedRoute` + `AppLayout` and guarded by `RoleRoute` across role dashboards (`/candidate`, `/employee`, `/hr`, `/manager`, `/admin`), admin directory (`/admin/users`), profile (`/profile`), jobs (`/jobs`, `/jobs/new`, `/jobs/recommended`, `/jobs/:jobId`, `/jobs/:jobId/edit`), applications (`/applications`), projects & team formation (`/projects`, `/projects/new`, `/projects/:projectId`, `/projects/:projectId/edit`, `/projects/:projectId/tasks/new`, `/team-formation`), tasks (`/tasks`, `/tasks/my`, `/tasks/:taskId`, `/tasks/:taskId/edit`), intelligence/analytics (`/recommendations`, `/analytics`), and notifications (`/notifications`).
  - **API Client (`services/api.js`):** Centralized `fetch` wrapper injecting `Authorization: Bearer <token>`, normalizing `VITE_API_BASE_URL` (baked as `/api` in Docker production builds; `http://localhost:8080` in local Vite dev), and broadcasting `401` unauthorized listeners.
- **Nginx (`frontend/nginx.conf`):**
  - Proxies `/api/` to `upstream backend_upstream { server backend:8080; keepalive 32; }` with `proxy_http_version 1.1`, clearing `Connection` for REST keepalive while supporting case-insensitive WebSocket upgrades (`~*websocket "upgrade"`).
  - Serves content-hashed Vite bundles under `/assets/` with `Cache-Control: public, max-age=31536000, immutable` and serves SPA deep links via `try_files $uri $uri/ /index.html;` with `no-cache, no-store, must-revalidate` and security headers.

---

## 3. Backend Layered Architecture

Spring Boot `4.1.1` (Java `21`) modularized by business domain under `com.taskmatch`:

1. **HTTP Filter & Security Layer:** `CorrelationIdFilter` (assigns/validates `X-Correlation-ID` + MDC), `JwtAuthenticationFilter`, `SecurityConfig` (stateless JWT chain, route RBAC, CORS, JSON security error handlers).
2. **Controllers (`27` controllers, `154` handlers; `5` `@Profile("!prod")` test routes excluded in `prod`):** Request validation (`@Valid`), pagination/sort allowlists, and `OwnershipSecurityHelper` calls.
3. **Service Layer (`@Transactional` boundaries):** Business workflows (`AuthService`, `JobService`, `JobApplicationService`, `ProjectService`, `TaskService`, `TeamFormationService`, `RecommendationService`, `AnalyticsService`, `AdminUserService`, `NotificationService`) plus `SkillCatalogInitializer` (`73` canonical system skills seeded idempotently on startup).
4. **Repository & Entity Layer (`Spring Data JPA` + `Hibernate`):** Explicit entity graphs / bulk-fetch methods (`UserSkillRepository`, `TaskRepository`, `RecommendationProfileService`) operating under `spring.jpa.open-in-view=false` (`ddl-auto=validate`).
5. **Cross-Cutting Error Handling:** `GlobalExceptionHandler` converts domain, validation, access, persistence, and `NoResourceFoundException` errors into sanitized `ApiErrorResponse` JSON.

---

## 4. Authentication & Authorization Request Flow

```mermaid
sequenceDiagram
    participant C as "Browser Client"
    participant N as "Nginx (:80)"
    participant F as "JwtAuthenticationFilter"
    participant S as "SecurityConfig + OwnershipHelper"
    participant B as "Service + PostgreSQL"

    C->>N: "GET /api/recommendations/tasks/1/employees (Bearer JWT)"
    N->>F: "Forwarded /api/* over keepalive HTTP/1.1"
    F->>B: "Lookup user by email & verify enabled == true"
    B-->>F: "User (MANAGER, enabled=true)"
    F->>S: "Authenticate Principal + ROLE_MANAGER"
    S->>B: "Verify task.project.manager.id == caller.id"
    B-->>S: "Ownership confirmed"
    S->>B: "Execute scoped recommendation query"
    B-->>C: "200 OK + X-Correlation-ID JSON payload"
```

---

## 5. Recommendation Engine & Workforce Intelligence

TaskMatch's recommendation system is **deterministic, rule-and-weight-based**, and explainable (not a trained black-box machine learning model):

```mermaid
flowchart TD
    Req["Recommendation Request"] --> Router["RecommendationStrategyDecisionService"]
    Router -->|"Authoritative Prod Path"| ProdJob["CandidateJobRecommendationStrategy (70% Skills + 30% Experience)"]
    Router -->|"Task Staffing Path"| ProdTask["EmployeeTaskRecommendationStrategy (70% Skills + 30% Workload)"]
    Router -.->|"Side-by-Side Prototype / Eval Only"| Knn["JobCandidateKnnRecommendationService (5-Dim Cosine Similarity)"]
    ProdJob --> Hist["RecommendationHistory + Feedback"]
    ProdTask --> Hist
```

- **Production Candidate-Job Ranking (`CANDIDATE_JOB_MATCH` — `CandidateJobRecommendationStrategy` & `CandidateJobScoringService`):**
  - Deterministic bounded scoring (`0.0–100.0`): **70% skill coverage & proficiency alignment** + **30% years-of-experience alignment** (when only one requirement category is present, it takes 100% weight).
  - Tie-breaker: score descending, then user/subject ID ascending. Default Top-K limit: `10`.
- **Production Employee-Task Ranking (`EMPLOYEE_TASK_MATCH` — `EmployeeTaskRecommendationStrategy`):**
  - Evaluates eligible `EMPLOYEE` accounts with project membership awareness: **70% required task skill & proficiency match** + **30% workload/capacity suitability** (`40h` default threshold).
- **Experimental Cosine Prototype (`CANDIDATE_JOB_KNN` — `JobCandidateKnnRecommendationService`):**
  - Computes cosine similarity over a 5-dimensional normalized feature vector (`skill_coverage`, `skill_proficiency`, `experience_alignment`, `location_alignment`, `keyword_alignment`) for offline/HR comparison (`/candidates/knn`, `/candidates/evaluation`, `/readiness`).
  - Does **not** replace `CANDIDATE_JOB_MATCH`; benchmark evaluations did not warrant promoting the cosine prototype over the weighted baseline, and `RecommendationStrategyDecisionService.resolveStrategy()` preserves `CANDIDATE_JOB_MATCH` as the authoritative production strategy.
- **Persistence & Performance:** `RecommendationProfileService` bulk-fetches candidate/employee users, profiles, skills, and workloads to avoid N+1 queries, backed by B-tree indexes added in `V3__add_recommendation_performance_indexes.sql`.

---

## 6. Persistence & Schema Management

- **PostgreSQL 16 (`taskmatch` DB):** `13` domain tables + `flyway_schema_history`.
- **Flyway Migrations (`classpath:db/migration`):** Executed automatically on startup using `FLYWAY_USER=taskmatch_migrator`; Hibernate enforces `spring.jpa.hibernate.ddl-auto=validate` against runtime role `taskmatch_app`.
- **Connection Pooling (`application.properties`):** HikariCP bounded at `maximum-pool-size=20`, `minimum-idle=5`, `connection-timeout=10000ms` (configurable via env vars).

See [DATABASE.md](DATABASE.md) for schema, role privileges, and backup/restore runbooks.

---

## 7. Docker Compose Topology & Security Boundaries

- **Container Privileges:** Backend runtime uses non-root `appuser:appgroup` on `eclipse-temurin:21-jre-alpine` (JRE only, zero JDK tools); Nginx worker processes run as `nginx`; all Compose services specify `security_opt: ["no-new-privileges:true"]`.
- **Resource Allocations (`docker-compose.yml` defaults):**
  - `postgres`: `512m` limit (`128m` reservation)
  - `backend`: `1024m` limit (`256m` reservation), JVM `-XX:MaxRAMPercentage=60.0 -XX:+UseG1GC`
  - `frontend`: `128m` limit (`32m` reservation)
- **Ignore Boundaries:** `.env`, `.env.*`, private keys (`*.pem`, `*.key`, `*.p12`, `*.pfx`), and local `backups/` are excluded from Git and Docker build contexts via `.gitignore`, `.dockerignore`, and `frontend/.dockerignore`.

---

## 8. Health Checks, Shutdown & Observability

- **Separated Liveness vs. Readiness (`HealthController`):**
  - `GET /api/health/live` confirms process responsiveness without hitting PostgreSQL (prevents container restart loops during brief DB hiccups).
  - `GET /api/health/ready` verifies database connectivity (`conn.isValid(3)` / `SELECT 1`), returning `200` (`UP`) or `503` (`DOWN`); used by Compose `depends_on: condition: service_healthy`.
- **Graceful Shutdown:** Exec-form `ENTRYPOINT` delivers `SIGTERM` directly to JVM PID `1`; `server.shutdown=graceful` (`20s` lifecycle phase timeout, `stop_grace_period: 30s` in Compose) drains active HTTP requests cleanly.
- **Logging (`logback-spring.xml`):** Structured JSON Logstash output to stdout in `prod`; human-readable ANSI console logging in `!prod`, both tagged with `correlationId` MDC.

See also: [API_DOCUMENTATION.md](API_DOCUMENTATION.md) | [SECURITY_AND_AUTHENTICATION.md](SECURITY_AND_AUTHENTICATION.md) | [DATABASE.md](DATABASE.md)
