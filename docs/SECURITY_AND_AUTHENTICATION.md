# TaskMatch Security and Authentication Guide

Reference covering authentication, JWT validation, password hashing, role-based access control (RBAC), object-level ownership isolation, CORS, production profile hardening, and known security limitations.

## Table of Contents

1. [Authentication Flow](#1-authentication-flow)
2. [JWT Issuance, Validation & Expiration](#2-jwt-issuance-validation--expiration)
3. [Password Hashing & Validation](#3-password-hashing--validation)
4. [Role Model & Authorization Matrix](#4-role-model--authorization-matrix)
5. [Object Ownership & Resource Scoping](#5-object-ownership--resource-scoping)
6. [Administrative Safeguards](#6-administrative-safeguards)
7. [Production Profile & Disabled Test Endpoints](#7-production-profile--disabled-test-endpoints)
8. [CORS & Browser Security Headers](#8-cors--browser-security-headers)
9. [Registration and Role-Provisioning Policy](#9-registration-and-role-provisioning-policy)
10. [Known Security Limitations & Pre-Deployment Controls](#10-known-security-limitations--pre-deployment-controls)

---

## 1. Authentication Flow

TaskMatch uses **stateless JWT Bearer authentication** (`SessionCreationPolicy.STATELESS` in `SecurityConfig`; `UserDetailsServiceAutoConfiguration` excluded in `application.properties`):

1. **Registration (`POST /api/auth/register`):** Validates email format, non-blank password, non-null role (`!= ADMIN`), and email uniqueness before hashing with BCrypt and persisting `User`.
2. **Login (`POST /api/auth/login`):** Looks up user by email, rejects disabled accounts (`!user.isEnabled()` → `401`), verifies password with `BCryptPasswordEncoder`, and returns a signed JWT (`LoginResponse`).
3. **Session Bootstrap (`GET /api/auth/me`):** Returns `{email, role}` for the authenticated `User` principal (`401` if unauthenticated or invalid token).
4. **Filter Chain (`JwtAuthenticationFilter`):** Extracts `Authorization: Bearer <token>`, loads the `User` from PostgreSQL on every request, rejects disabled accounts, validates signature & expiration, and sets `SecurityContextHolder` authorities (`ROLE_<ROLE>`).

Unauthenticated requests to protected endpoints return HTTP `401 Unauthorized` (`ApiErrorResponse`); authenticated callers lacking role or ownership permissions return HTTP `403 Forbidden`.

---

## 2. JWT Issuance, Validation & Expiration

- **Signing Algorithm & Key Strength (`JwtProperties`, `JwtService`):**
  - Signed with HMAC-SHA (`Keys.hmacShaKeyFor`) using `jwt.secret` (`${JWT_SECRET}`).
  - No fallback default exists in `application.properties`; `JwtProperties.validate()` fails application startup if `JWT_SECRET` is null, blank, or shorter than **`32` UTF-8 bytes (`256` bits)**.
- **Claims:**
  - `sub`: user email address
  - `role`: enum name (`CANDIDATE`, `EMPLOYEE`, `HR`, `MANAGER`, `ADMIN`)
  - `iat` / `exp`: issued-at and expiration timestamps
- **Expiration:** Configured by `jwt.expiration-ms` (`${JWT_EXPIRATION:${JWT_EXPIRATION_MS:86400000}}`, default `24` hours).
- **Live Revocation on Account Disable:** Because `JwtAuthenticationFilter` loads `User` from PostgreSQL and checks `user.isEnabled()` on every request, disabling an account immediately invalidates active tokens even prior to `exp`.
- **Token Storage in Frontend:** `frontend/src/services/api.js` stores the JWT in `localStorage` under key `taskmatch_token` and triggers global `401` logout/redirect callbacks on token expiry or rejection.

---

## 3. Password Hashing & Validation

- `SecurityConfig` configures Spring Security's `BCryptPasswordEncoder` (salted adaptive hash, never plaintext or reversible encryption).
- Password hashes are never included in DTO responses (`LoginResponse`, `RegisterResponse`, `AdminUserSummaryResponse`, `AdminUserDetailsResponse`, `/api/auth/me`).

---

## 4. Role Model & Authorization Matrix

| Role | Dashboard Route | Core Permissions Summary | Explicitly Denied Scope |
| :--- | :--- | :--- | :--- |
| `CANDIDATE` | `/candidate` | Profile/skills, browse open/all jobs, apply/withdraw own applications, personalized job recommendations (`/api/recommendations/jobs/my`) | HR candidate rankings, job creation/editing, internal projects/tasks/workload, analytics, admin APIs |
| `EMPLOYEE` | `/employee` | View enrolled projects & tasks, update assigned task status/progress, personal workload/match/suitability/forecast views | Creating/deleting projects or tasks, modifying task skills or assignments, other employees' private assignments, HR/Admin tools |
| `HR` | `/hr` | Create/update/open/close jobs, review/update applications, recruiter candidate recommendations (`/api/recommendations/jobs/**`), workforce/job/application analytics, recommendation history/feedback | Internal projects, tasks, assignments, workload rebalancing, user administration (`/api/admin/**`) |
| `MANAGER` | `/manager` | Create/manage own projects & memberships, manage own/standalone tasks & assignments, team formation, delivery risk, rebalance, task employee recommendations, project/task/workload analytics | Other managers' projects & project-linked tasks (`403`), HR job/application mutations, `/api/admin/**` |
| `ADMIN` | `/admin` | Global access across HR, Manager, and operational domains + user directory, role updates, and account enable/disable (`/api/admin/users/**`) | Self-demotion from `ADMIN` and self-deactivation |

---

## 5. Object Ownership & Resource Scoping

Route-level RBAC in `SecurityConfig` is reinforced by object-level verification in `OwnershipSecurityHelper` and domain controllers/services:

- **Manager Project & Task Scoping:**
  - `OwnershipSecurityHelper.requireProjectManageAccess` / `requireProjectReadAccess` restrict `MANAGER` callers to projects where `project.manager.id == user.id`. `ADMIN` retains global visibility.
  - `GET /api/projects?managerId=...` rejects querying another manager's `managerId` (`403`).
  - Task mutations (`PUT`/`DELETE` tasks, task skills, assignments, task recommendations, suitability, remediation simulation, rebalance candidates) validate `project == null || project.manager.id == caller.id` under `spring.jpa.open-in-view=false`.
  - List endpoints (`/api/tasks`, `/api/tasks/filter`, `/api/tasks/unassigned`, `/api/tasks/status/*`, `/api/tasks/priority/*`, `/api/task-assignments`) filter out tasks belonging to other managers' projects for `MANAGER` callers.
- **Employee Assignment & Membership Restrictions:**
  - Employees can read project details, memberships, tasks, and assignments only when enrolled in the project or assigned to the task.
  - `PUT /api/tasks/my/{taskId}/status` and `PUT /api/tasks/{taskId}/execution` reject employees not assigned to `taskId` (`403`/`AccessDeniedException`).
  - `GET /api/task-assignments/employee/{employeeId}` rejects employees querying another employee's ID (`403`).
- **Candidate & Notification Isolation:**
  - Candidates cannot pass a target candidate ID to `/api/recommendations/jobs/my` or `/api/applications/my`; `PUT /api/applications/{id}/withdraw` verifies application ownership (`403` for non-owners).
  - `/api/notifications/**` restricts read/mark-read operations strictly to `recipient_user_id == caller.id`.

---

## 6. Administrative Safeguards

Enforced by `AdminUserController` (`/api/admin/users`) and `AdminUserService`:
- Strictly requires `ROLE_ADMIN`.
- Rejects attempts by an admin to disable their own account or change their own role away from `ADMIN`.
- Enforces an explicit `sort` property allowlist (`id`, `email`, `role`, `enabled`, `createdAt`, `updatedAt`) and bounded page sizes (`1..100`) — matching `JobApplicationController`'s sort allowlist (`id`, `appliedAt`, `updatedAt`, `status`).

---

## 7. Production Profile & Disabled Test Endpoints

- Setting `SPRING_PROFILES_ACTIVE=prod` activates `application-prod.properties` (disabling raw SQL console output `show-sql=false`, setting Hibernate SQL loggers to `WARN`, and emitting structured Logstash JSON console logs via `logback-spring.xml`).
- `AuthTestController` (`/api/test/{candidate,employee,hr,manager,admin}`) is annotated with `@Profile("!prod")`. In `prod`, the controller bean is not loaded and `GlobalExceptionHandler` handles `NoResourceFoundException` with HTTP `404` (`401` if unauthenticated, `403` if mismatched role, `404` even for matching role).
- API error responses from `GlobalExceptionHandler` and `SecurityConfig` never include stack traces, SQL strings, class names, or secrets, and include `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`.

---

## 8. CORS & Browser Security Headers

- **CORS (`SecurityConfig.corsConfigurationSource`):**
  - Origins are externalized via `CORS_ALLOWED_ORIGINS` (`cors.allowed-origins`, defaulting to `http://localhost:5173,http://127.0.0.1:5173` for local Vite development).
  - `allowCredentials` is `true`, and `SecurityConfig` fails startup if any configured origin contains wildcard `*`.
  - Allowed methods: `GET, POST, PUT, PATCH, DELETE, OPTIONS`; allowed headers include `Authorization` and `X-Correlation-ID`.
  - Under the Docker Compose Nginx deployment, browser requests hit same-origin `/api/...`, so CORS preflights are avoided.
- **Nginx Security Headers (`frontend/nginx.conf`):**
  - `server_tokens off;`
  - Root SPA responses include `Cache-Control: no-cache, no-store, must-revalidate`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy`, and `Content-Security-Policy` (`default-src 'self'`, `connect-src 'self'`, `frame-ancestors 'none'`).

---

## 9. Registration and Role-Provisioning Policy

- **Current Implemented Behavior (`AuthService.register`):**
  - Public `POST /api/auth/register` rejects `Role.ADMIN` (`IllegalArgumentException` → `400 Bad Request`).
  - Public `POST /api/auth/register` **currently permits self-registration for `CANDIDATE`, `EMPLOYEE`, `HR`, and `MANAGER`**.
- **Deployment Risk & Pending Policy Action:**
  - Allowing unauthenticated callers on the public internet to self-register as `HR` or `MANAGER` grants immediate access to job management, candidate rankings, project management, and workforce views.
  - **Recommended before public production launch (requires explicit project decision before altering existing workflows/tests):** Restrict public self-registration strictly to `Role.CANDIDATE`, provisioning internal roles (`EMPLOYEE`, `HR`, `MANAGER`, additional `ADMIN`) via administrator workflows.

---

## 10. Known Security Limitations & Pre-Deployment Controls

1. **No Login / Registration Rate Limiting:** Neither Spring Security nor `frontend/nginx.conf` currently enforces request rate limiting or temporary IP/account backoff on `POST /api/auth/login` or `POST /api/auth/register`. Production exposure requires edge throttling (`limit_req_zone` in Nginx behind trusted proxies) and/or distributed rate limiting (e.g., Redis + Bucket4j) that avoids permanent lockout DoS from spoofed headers.
2. **HTTP-Only Container Edge (`80:80`):** The Compose `frontend` container serves plain HTTP on port `80` without HSTS (`Strict-Transport-Security`). Public deployment requires terminating TLS `1.2/1.3` at an external reverse proxy/load balancer, redirecting HTTP → HTTPS, and enabling HSTS only after HTTPS is verified.
3. **`taskmatch_app` Privilege on `flyway_schema_history`:** PostgreSQL `ALTER DEFAULT PRIVILEGES` currently permits `taskmatch_app` DML (`INSERT`, `UPDATE`, `DELETE`) on `public.flyway_schema_history`; execute `REVOKE INSERT, UPDATE, DELETE ON public.flyway_schema_history FROM taskmatch_app;` during production database provisioning.
4. **Public Registration Scope:** Restrict internal role self-registration (`EMPLOYEE`, `HR`, `MANAGER`) prior to open public exposure (Section 9).
5. **Single-Secret JWT Rotation:** Rotating `JWT_SECRET` immediately invalidates active tokens until users re-authenticate.

See also: [API_DOCUMENTATION.md](API_DOCUMENTATION.md) | [ARCHITECTURE.md](ARCHITECTURE.md) | [DATABASE.md](DATABASE.md)
