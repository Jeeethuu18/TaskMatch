# TaskMatch API Documentation

Complete reference for the TaskMatch REST API based on the Spring Boot backend controllers, DTO validation contracts, and Spring Security authorization rules.

> **Base URL Conventions**
> - **Direct backend (local dev):** `http://localhost:8080`
> - **Docker Compose / Nginx proxy:** same-origin `/api/...` proxied to internal `backend:8080`

## Table of Contents

1. [Conventions, Headers & Error Format](#1-conventions-headers--error-format)
2. [Health & Readiness](#2-health--readiness)
3. [Authentication & Current User](#3-authentication--current-user)
4. [Profiles & Skills](#4-profiles--skills)
5. [Jobs & Applications](#5-jobs--applications)
6. [Projects, Memberships & Project Tasks](#6-projects-memberships--project-tasks)
7. [Tasks, Task Skills & Assignments](#7-tasks-task-skills--assignments)
8. [Recommendations, History & Governance](#8-recommendations-history--governance)
9. [Team Formation](#9-team-formation)
10. [Task Matching, Suitability, Risk, Rebalance & Capacity Intelligence](#10-task-matching-suitability-risk-rebalance--capacity-intelligence)
11. [Analytics & Notifications](#11-analytics--notifications)
12. [Administrative User Management](#12-administrative-user-management)

---

## 1. Conventions, Headers & Error Format

### Authentication & Request Headers
- **Authentication:** Stateless JWT Bearer token sent via `Authorization: Bearer <token>` on all non-public endpoints.
- **Correlation Tracking:** Clients may send `X-Correlation-ID` (alphanumeric, `_`, `.`, `-`, up to 64 characters); otherwise `CorrelationIdFilter` generates a UUID and echoes `X-Correlation-ID` on every response.
- **Content Type:** `application/json` for all JSON request and response bodies (`GET /api/health` returns `text/plain`).

### Standardized Error Contract (`ApiErrorResponse`)
All exceptions handled by `GlobalExceptionHandler` and Spring Security entry/access-denied handlers return `ApiErrorResponse` (with null fields omitted via `@JsonInclude(NON_NULL)`):

```json
{
  "timestamp": "2026-12-07T15:30:00Z",
  "status": 400,
  "error": "title: Title is required",
  "message": "Request validation failed",
  "path": "/api/jobs",
  "correlationId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "validationErrors": {
    "title": "Title is required"
  }
}
```

### Standard HTTP Status Codes
- `200 OK`: Successful read or update.
- `201 Created`: Resource created (`POST /api/profile`, `POST /api/profile/skills`, `POST /api/jobs`, `POST /api/applications`, `POST /api/projects`, `POST /api/projects/{projectId}/members`, `POST /api/projects/{projectId}/tasks`, `POST /api/tasks`, `POST /api/tasks/{taskId}/skills`, `POST /api/task-assignments`).
- `204 No Content`: Successful deletion (`DELETE /api/profile/skills/{skillId}`, `/api/projects/{id}`, `/api/projects/{projectId}/members/{membershipId}`, `/api/tasks/{taskId}`, `/api/tasks/{taskId}/skills/{skillId}`, `/api/task-assignments/task/{taskId}/employee/{employeeId}`).
- `400 Bad Request`: Bean validation failure, malformed JSON, invalid enum/type, unsupported sort field, or illegal argument.
- `401 Unauthorized`: Missing, expired, malformed JWT, or invalid login credentials.
- `403 Forbidden`: Authenticated caller lacks required role or object ownership.
- `404 Not Found`: Target entity does not exist, disabled `/api/test/*` in `prod`, or unmapped route (`NoResourceFoundException`).
- `409 Conflict`: Illegal state transition or database unique/integrity constraint violation (`DataIntegrityViolationException`).
- `500 Internal Server Error`: Unexpected server error (sanitized; never leaks SQL/stack traces).
- `503 Service Unavailable`: Readiness probe database check failure (`GET /api/health/ready`).

---

## 2. Health & Readiness

Controller: `HealthController` (`/api/health`) — **Public (`permitAll`)**.

| Method & Path | Purpose | Response & Status Codes |
| :--- | :--- | :--- |
| `GET /api/health` | Legacy plain-text liveness message | `200 OK` (`"TaskMatch API is running!"`) |
| `GET /api/health/live` | Process liveness probe (independent of DB status) | `200 OK` (`{"status":"UP"}`) |
| `GET /api/health/ready` | Database-aware readiness probe (`conn.isValid(3)` / `SELECT 1`) | `200 OK` (`{"status":"UP","components":{"database":"UP"}}`) or `503` (`DOWN`) |

---

## 3. Authentication & Current User

Controller: `AuthController` (`/api/auth`).

### `POST /api/auth/register`
- **Access:** Public (`permitAll`).
- **Policy Note:** Rejects `role=ADMIN` (`400 Bad Request`), while currently permitting `CANDIDATE`, `EMPLOYEE`, `HR`, and `MANAGER`. See [SECURITY_AND_AUTHENTICATION.md](SECURITY_AND_AUTHENTICATION.md#9-registration-and-role-provisioning-policy).
- **Request Body (`RegisterRequest`):**
  ```json
  {
    "email": "alex.candidate@example.com",
    "password": "ExampleUserPass!123",
    "role": "CANDIDATE"
  }
  ```
- **Validation:** `email` (`@NotBlank`, `@Email`), `password` (`@NotBlank`), `role` (`@NotNull`). Duplicate email returns `400 Bad Request` (`EmailAlreadyExistsException`).
- **Response (`200 OK` `RegisterResponse`):** `{"id": 1, "email": "alex.candidate@example.com", "role": "CANDIDATE"}`.

### `POST /api/auth/login`
- **Access:** Public (`permitAll`).
- **Request Body (`LoginRequest`):**
  ```json
  {
    "email": "alex.candidate@example.com",
    "password": "ExampleUserPass!123"
  }
  ```
- **Response (`200 OK` `LoginResponse`):**
  ```json
  {
    "id": 1,
    "email": "alex.candidate@example.com",
    "role": "CANDIDATE",
    "message": "Login successful",
    "token": "<jwt-bearer-token>"
  }
  ```
- **Errors:** Invalid credentials or disabled account (`user.enabled == false`) return `401 Unauthorized`.

### `GET /api/auth/me`
- **Access:** Any valid authenticated JWT (`authenticated`).
- **Response (`200 OK`):** `{"email": "alex.candidate@example.com", "role": "CANDIDATE"}` (`401` if unauthenticated).

### Non-Production Role Verification Endpoints (`@Profile("!prod")`)
Controller: `AuthTestController` (`/api/test`) — **Excluded when `SPRING_PROFILES_ACTIVE=prod`** (returns `401` unauthenticated, `403` wrong role, `404` for matching role in `prod`). Used strictly in automated role-authorization tests (`!prod`):
- `GET /api/test/candidate` (`ROLE_CANDIDATE`)
- `GET /api/test/employee` (`ROLE_EMPLOYEE`)
- `GET /api/test/hr` (`ROLE_HR`)
- `GET /api/test/manager` (`ROLE_MANAGER`)
- `GET /api/test/admin` (`ROLE_ADMIN`)

---

## 4. Profiles & Skills

### Current-User Profile (`UserProfileController` — `/api/profile`)
All endpoints require authentication and resolve identity solely from the authenticated JWT principal (`User`), never a client-supplied user ID.

| Method & Path | Purpose | Request Body / Validation | Success Status |
| :--- | :--- | :--- | :--- |
| `GET /api/profile` | Retrieve current user's profile (`404` if not yet created) | None | `200 OK` (`UserProfileResponse`) |
| `POST /api/profile` | Create profile for current user (`409` if already exists) | None | `201 Created` (`UserProfileResponse`) |
| `PUT /api/profile/basic` | Update personal details | `BasicProfileUpdateRequest`: `firstName` (`<=50`), `lastName` (`<=50`), `phone` (`<=20`), `location` (`<=150`), `bio` (`<=1000`) | `200 OK` |
| `PUT /api/profile/professional` | Update experience & title | `ProfessionalProfileUpdateRequest`: `yearsOfExperience` (`>=0`), `currentJobTitle` (`<=100`), `education` (`<=200`) | `200 OK` |

```json
{
  "firstName": "Alex",
  "lastName": "Rivera",
  "phone": "+1-555-0100",
  "location": "Remote",
  "bio": "Backend Java and PostgreSQL developer."
}
```

### Current-User Skills (`UserSkillController` — `/api/profile/skills`)
All endpoints require authentication and operate on the authenticated user's own skills.

| Method & Path | Purpose | Request Body / Validation | Success Status |
| :--- | :--- | :--- | :--- |
| `GET /api/profile/skills` | List current user's skills | None | `200 OK` (`List<UserSkillResponse>`) |
| `POST /api/profile/skills` | Add catalog skill (`409` on duplicate user/skill) | `AddUserSkillRequest`: `skillId` (`@NotNull`), `proficiency` (`1..5`, default `1`) | `201 Created` |
| `GET /api/profile/skills/{skillId}` | Get a specific user skill by catalog `skillId` | Path `skillId` | `200 OK` (`404` if missing) |
| `PUT /api/profile/skills/{skillId}` | Update proficiency (`1..5`) | `UpdateUserSkillRequest`: `proficiency` (`@NotNull`, `1..5`) | `200 OK` |
| `DELETE /api/profile/skills/{skillId}` | Remove skill from current user | Path `skillId` | `204 No Content` |

### System Skill Catalog (`SkillController` — `/api/skills`)
Read-only for any authenticated user (`CANDIDATE`, `EMPLOYEE`, `HR`, `MANAGER`, `ADMIN`).
- `GET /api/skills` → `200 OK` (`List<SkillResponse>` containing `{id, name}` across seeded canonical skills)
- `GET /api/skills/{id}` → `200 OK` (`SkillResponse`, or `404` if not found)

---

## 5. Jobs & Applications

### Jobs (`JobController` — `/api/jobs`)
- **Read endpoints (`authenticated` — all roles):**
  - `GET /api/jobs` — list all jobs (`List<JobResponse>`)
  - `GET /api/jobs/{jobId}` — job details (`404` if missing)
  - `GET /api/jobs/status/{status}` — filter by `JobStatus` (`OPEN`, `CLOSED`, `DRAFT`)
  - `GET /api/jobs/employment-type/{employmentType}` — filter by `EmploymentType` (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`, `FREELANCE`)
  - `GET /api/jobs/location/{location}` — filter by location
  - `GET /api/jobs/filter?status=&employmentType=` — optional combined filter
- **Write endpoints (`HR`, `ADMIN` only — `403` for other roles):**
  - `POST /api/jobs` (`201 Created`) & `PUT /api/jobs/{jobId}` (`200 OK`) accept `JobCreateRequest` / `JobUpdateRequest`:
    ```json
    {
      "title": "Senior Java Engineer",
      "description": "Design and build Spring Boot REST services.",
      "location": "Remote",
      "employmentType": "FULL_TIME",
      "status": "OPEN"
    }
    ```
    Validation: `title` (`@NotBlank`, `<=150`), `description` (`@NotBlank`), `location` (`<=150`), `employmentType` (`@NotNull`), `status` (`@NotNull`).
  - `PUT /api/jobs/{jobId}/open` (`200 OK`) — transitions job status to `OPEN`.
  - `PUT /api/jobs/{jobId}/close` (`200 OK`) — transitions job status to `CLOSED`.

### Job Applications (`JobApplicationController` — `/api/applications`)

| Method & Path | Role & Ownership | Parameters / Body | Success / Errors |
| :--- | :--- | :--- | :--- |
| `POST /api/applications` | `CANDIDATE` (uses JWT identity) | `ApplyJobRequest`: `{"jobId": 1}` (`@NotNull`) | `201 Created`; `404` missing job; `409` duplicate or non-open job |
| `GET /api/applications/my` | `CANDIDATE` (own applications only) | None | `200 OK` (`List<JobApplicationResponse>`) |
| `GET /api/applications/my/job/{jobId}` | `CANDIDATE` (own application for job) | Path `jobId` | `200 OK` (`404` if not applied) |
| `PUT /api/applications/{applicationId}/withdraw` | `CANDIDATE` (**owner check** — rejects non-owner with `403`) | Path `applicationId` | `200 OK` (`WITHDRAWN`); `403` if another user's application |
| `GET /api/applications/{applicationId}` | `HR`, `ADMIN` | Path `applicationId` | `200 OK` (`404` if missing) |
| `GET /api/applications/job/{jobId}` | `HR`, `ADMIN` | Path `jobId`; optional `page` (`>=0`), `size` (`1..100`, default `20`), `sort` (allowlisted: `id`, `appliedAt`, `updatedAt`, `status`) | `200 OK` (`Page` when `page` or `size` provided, else `List`) |
| `GET /api/applications/status/{status}` | `HR`, `ADMIN` | Path `status` (`APPLIED`, `UNDER_REVIEW`, `SHORTLISTED`, `REJECTED`, `ACCEPTED`, `WITHDRAWN`); optional `page`, `size`, `sort` | `200 OK` (`Page` or `List`) |
| `PUT /api/applications/{applicationId}/status` | `HR`, `ADMIN` | `UpdateApplicationStatusRequest`: `{"status": "SHORTLISTED"}` | `200 OK`; `409` on invalid workflow transition |

---

## 6. Projects, Memberships & Project Tasks

Enforced via `SecurityConfig` + `OwnershipSecurityHelper`: `ADMIN` has global access; `MANAGER` is scoped to projects they manage (`project.manager.id == caller.id`); `EMPLOYEE` has read access strictly to projects where they are an enrolled member (`project_memberships`); `CANDIDATE` and `HR` receive `403`.

### Projects (`ProjectController` — `/api/projects`)

| Method & Path | Role & Ownership | Parameters / Request Body | Success |
| :--- | :--- | :--- | :--- |
| `POST /api/projects` | `MANAGER`, `ADMIN` (Manager cannot assign `managerId` to another user → `403`) | `ProjectCreateRequest`: `name` (`@NotBlank`, `<=150`), `description`, `managerId` (`@NotNull`), `startDate`, `targetEndDate` | `201 Created` (`ProjectResponse`) |
| `GET /api/projects` | `MANAGER` (own projects only; other `managerId` → `403`), `ADMIN` (all/filtered) | Optional `managerId`, `status` (`PLANNING`, `ACTIVE`, `ON_HOLD`, `COMPLETED`, `CANCELLED`) | `200 OK` (`List<ProjectResponse>`) |
| `GET /api/projects/my` | `EMPLOYEE` (own memberships) | None | `200 OK` (`List<ProjectMembershipResponse>`) |
| `GET /api/projects/managed/summary` | `MANAGER`, `ADMIN` (scoped to caller's `userId`) | None | `200 OK` (`ManagerDashboardSummaryResponse`) |
| `GET /api/projects/{id}` | `ADMIN`, owning `MANAGER`, or enrolled `EMPLOYEE` (`requireProjectReadAccess`) | Path `id` | `200 OK` (`ProjectResponse`) |
| `GET /api/projects/{id}/overview` | `ADMIN` or owning `MANAGER` (`requireProjectManageAccess`) | Path `id` | `200 OK` (`ProjectOperationalViewResponse`) |
| `PUT /api/projects/{id}` | `ADMIN` or owning `MANAGER` (`requireProjectManageAccess`) | `ProjectUpdateRequest`: `name`, `description`, `managerId`, `startDate`, `targetEndDate` | `200 OK` (`ProjectResponse`) |
| `PUT /api/projects/{id}/status` | `ADMIN` or owning `MANAGER` (`requireProjectManageAccess`) | `ProjectStatusUpdateRequest`: `{"status": "ACTIVE"}` | `200 OK` (`ProjectResponse`) |
| `DELETE /api/projects/{id}` | `ADMIN` or owning `MANAGER` (`requireProjectManageAccess`) | Path `id` | `204 No Content` |

### Project Memberships (`ProjectMembershipController` — `/api/projects/{projectId}/members`)

| Method & Path | Role & Ownership | Body / Notes | Success |
| :--- | :--- | :--- | :--- |
| `POST /api/projects/{projectId}/members` | `ADMIN` or owning `MANAGER` | `ProjectMembershipCreateRequest`: `employeeId` (`@NotNull`), `membershipRole` (`LEAD`, `MEMBER`, `CONTRIBUTOR`) | `201 Created` |
| `GET /api/projects/{projectId}/members` | `ADMIN`, owning `MANAGER`, enrolled `EMPLOYEE` | List project members | `200 OK` |
| `GET /api/projects/{projectId}/members/{membershipId}` | `ADMIN`, owning `MANAGER`, enrolled `EMPLOYEE` | Verify membership belongs to `projectId` | `200 OK` |
| `PUT /api/projects/{projectId}/members/{membershipId}` | `ADMIN` or owning `MANAGER` | `ProjectMembershipUpdateRequest`: `membershipRole` (`@NotNull`) | `200 OK` |
| `DELETE /api/projects/{projectId}/members/{membershipId}` | `ADMIN` or owning `MANAGER` | Remove member | `204 No Content` |

### Project-Scoped Tasks (`ProjectTaskController` — `/api/projects/{projectId}/tasks`)
- `POST /api/projects/{projectId}/tasks` — `ADMIN` or owning `MANAGER` (`201 Created`, `TaskCreateRequest`)
- `GET /api/projects/{projectId}/tasks?status=` — `ADMIN`, owning `MANAGER`, or enrolled `EMPLOYEE` (`200 OK`, optional `TaskStatus` filter)

---

## 7. Tasks, Task Skills & Assignments

For `MANAGER` callers, `OwnershipSecurityHelper` allows managing/reading tasks belonging to their own projects and standalone tasks (`project == null`), while rejecting tasks in other managers' projects (`403`).

### Tasks (`TaskController` — `/api/tasks`)

| Method & Path | Role & Ownership | Parameters / Body | Success |
| :--- | :--- | :--- | :--- |
| `GET /api/tasks/my` | `EMPLOYEE` | Optional `status` (`TODO`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`) | `200 OK` (`List<EmployeeTaskResponse>`) |
| `PUT /api/tasks/my/{taskId}/status` | `EMPLOYEE` (must be assigned to `taskId`) | `EmployeeTaskStatusUpdateRequest`: `{"status": "IN_PROGRESS"}` | `200 OK` (`EmployeeTaskResponse`) |
| `GET /api/tasks/my/workload` | `EMPLOYEE` | `capacityThreshold` (`default=40`) | `200 OK` (`EmployeeWorkloadResponse`) |
| `GET /api/tasks/my/overdue` | `EMPLOYEE` | None | `200 OK` (`List<EmployeeTaskResponse>`) |
| `GET /api/tasks/my/due-soon` | `EMPLOYEE` | `days` (`default=7`) | `200 OK` (`List<EmployeeTaskResponse>`) |
| `GET /api/tasks` | `MANAGER` (scoped), `ADMIN` (all) | None | `200 OK` (`List<TaskResponse>`) |
| `GET /api/tasks/filter` | `MANAGER` (scoped), `ADMIN` | Optional `status`, `priority` (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) | `200 OK` |
| `GET /api/tasks/unassigned` | `MANAGER` (scoped), `ADMIN` | None | `200 OK` |
| `GET /api/tasks/{taskId}` | `ADMIN`, owning `MANAGER`, assigned/member `EMPLOYEE` | Path `taskId` | `200 OK` (`TaskResponse`) |
| `GET /api/tasks/status/{status}` | `MANAGER` (scoped), `ADMIN` | Path `status` | `200 OK` |
| `GET /api/tasks/priority/{priority}` | `MANAGER` (scoped), `ADMIN` | Path `priority` | `200 OK` |
| `GET /api/tasks/employee/{employeeId}/workload` | `MANAGER`, `ADMIN` | `capacityThreshold` (`default=40`) | `200 OK` |
| `GET /api/tasks/employee/{employeeId}/overdue` | `MANAGER`, `ADMIN` | Path `employeeId` | `200 OK` |
| `GET /api/tasks/workload` | `MANAGER`, `ADMIN` | `capacityThreshold` (`default=40`), optional `overloaded` (`Boolean`) | `200 OK` |
| `GET /api/tasks/overdue` | `MANAGER`, `ADMIN` | Optional `priority` | `200 OK` |
| `GET /api/tasks/due-soon` | `MANAGER`, `ADMIN` | `days` (`default=7`) | `200 OK` |
| `GET /api/tasks/summary` | `MANAGER`, `ADMIN` | `dueSoonDays` (`default=7`) | `200 OK` (`TaskSummaryResponse`) |
| `POST /api/tasks` | `MANAGER` (project must be owned if `projectId` set), `ADMIN` | `TaskCreateRequest`: `title` (`<=150`), `description`, `status`, `priority`, `estimatedHours` (`>=0`), `dueDate`, optional `projectId` | `201 Created` |
| `PUT /api/tasks/{taskId}` | `ADMIN` or managing `MANAGER` | `TaskUpdateRequest` (also validates target `projectId` ownership if set) | `200 OK` |
| `PUT /api/tasks/{taskId}/status` | `ADMIN` or managing `MANAGER` | `TaskStatusUpdateRequest` | `200 OK` |
| `PUT /api/tasks/{taskId}/execution` | `ADMIN`, managing `MANAGER`, or **assigned** `EMPLOYEE` | `TaskExecutionUpdateRequest`: `status`, `progressPercentage` (`0..100`) | `200 OK` |
| `DELETE /api/tasks/{taskId}` | `ADMIN` or managing `MANAGER` | Path `taskId` | `204 No Content` |

### Task Skill Requirements (`TaskSkillController` — `/api/tasks/{taskId}/skills`)
- `POST /api/tasks/{taskId}/skills` (`ADMIN`/managing `MANAGER` → `201`): `TaskSkillCreateRequest` (`skillId`, `minimumProficiency` `1..5`).
- `GET /api/tasks/{taskId}/skills` (`ADMIN`/managing `MANAGER`/assigned or project-member `EMPLOYEE` → `200`).
- `PUT /api/tasks/{taskId}/skills/{skillId}` (`ADMIN`/managing `MANAGER` → `200`): `TaskSkillUpdateRequest` (`minimumProficiency` `1..5`).
- `DELETE /api/tasks/{taskId}/skills/{skillId}` (`ADMIN`/managing `MANAGER` → `204`).

### Task Assignments (`TaskAssignmentController` — `/api/task-assignments`)
- `POST /api/task-assignments` (`ADMIN`/managing `MANAGER` → `201`): `TaskAssignmentCreateRequest` (`{"taskId": 1, "employeeId": 5}`).
- `GET /api/task-assignments/{assignmentId}` (`ADMIN`/owning `MANAGER`/assigned or project-member `EMPLOYEE` → `200`).
- `GET /api/task-assignments/task/{taskId}` (`ADMIN`/owning `MANAGER`/assigned or project-member `EMPLOYEE` → `200`).
- `GET /api/task-assignments/employee/{employeeId}` (`ADMIN`, `MANAGER`, or **self** `EMPLOYEE` → `200`, other employees `403`).
- `GET /api/task-assignments` (`MANAGER` scoped / `ADMIN` global → `200`).
- `GET /api/task-assignments/task/{taskId}/employee/{employeeId}` (`ADMIN`/owning `MANAGER`/assigned or member `EMPLOYEE` → `200`).
- `DELETE /api/task-assignments/task/{taskId}/employee/{employeeId}` (`ADMIN`/managing `MANAGER` → `204`).

---

## 8. Recommendations, History & Governance

Controller: `RecommendationController` (`/api/recommendations`).

| Method & Path | Role & Ownership | Query Params / Body | Notes & Status |
| :--- | :--- | :--- | :--- |
| `GET /api/recommendations/jobs/my` | `CANDIDATE` (strictly authenticated user's profile) | `limit` (`1..50`, default `10`) | Personalized open-job ranking (`70%` skills / `30%` experience) |
| `GET /api/recommendations/jobs/{jobId}/candidates` | `HR`, `ADMIN` | Optional `limit` (`>0`), `skills` (e.g., `Java:3,SQL:2`), `minExperience` (`>=0`) | Authoritative `CANDIDATE_JOB_MATCH` ranking (`200 OK`) |
| `GET /api/recommendations/jobs/{jobId}/candidates/knn` | `HR`, `ADMIN` | `limit` (`default=10`), `skills`, `minExperience`, `location`, `keywords` | Experimental cosine prototype alongside baseline |
| `GET /api/recommendations/jobs/{jobId}/candidates/evaluation` | `HR`, `ADMIN` | `limit` (`default=10`, `>0`) | Side-by-side baseline vs KNN comparison |
| `GET /api/recommendations/readiness` | `HR`, `ADMIN` | `strategy` (`default=CANDIDATE_JOB_KNN`), optional `jobId`, `limit` (`default=10`) | Read-only governance gate check |
| `GET /api/recommendations/tasks/{taskId}/employees` | `ADMIN` or owning `MANAGER` (`enforceTaskRecommendationOwnership`) | Optional `limit` (`>0`) | Employee-to-task ranking (`70%` skills / `30%` workload) |
| `GET /api/recommendations/history` | `HR`, `MANAGER`, `ADMIN` | Optional `strategy`, `targetType` (`JOB`,`TASK`,`PROJECT`), `targetId`, `subjectType` (`CANDIDATE`,`EMPLOYEE`), `subjectId`, `feedbackStatus` | Historical recommendation records (`200 OK`) |
| `GET /api/recommendations/history/{historyId}` | `HR`, `MANAGER`, `ADMIN` | Path `historyId` | Single record (`404` if missing) |
| `POST /api/recommendations/history/{historyId}/feedback` | `HR`, `MANAGER`, `ADMIN` | `RecommendationFeedbackRequest`: `status` (`NONE`,`ACCEPTED`,`REJECTED`,`IGNORED`), optional `comment` (`<=1000`) | Records feedback & user ID (`200 OK`) |
| `GET /api/recommendations/analytics` | `HR`, `MANAGER`, `ADMIN` | Same filters as `/history` + ISO `generatedFrom`, `generatedTo` | Overall quality/feedback analytics |
| `GET /api/recommendations/analytics/strategies` | `HR`, `MANAGER`, `ADMIN` | Same filters as `/analytics` | Per-strategy evaluation metrics |

---

## 9. Team Formation

Controller: `TeamFormationController` (`/api/projects/{projectId}/team-formation`) — **`MANAGER` (owning project only) or `ADMIN`**. URL `projectId` always overrides any `projectId` field in the JSON body.

| Method & Path | Purpose | Request Body (`Team*Request`) | Response |
| :--- | :--- | :--- | :--- |
| `POST /api/projects/{projectId}/team-formation/evaluate` | Evaluate staffing readiness & ranked employee fit | `TeamFormationRequest`: `requiredSkillIds`, `requiredSkillProficiencies`, `minimumExperienceYears`, `requestedTeamSize` | `TeamFormationEvaluation` (`200 OK`) |
| `GET /api/projects/{projectId}/team-formation/candidates` | List eligible employee snapshots for project | None | `List<TeamFormationCandidate>` (`200 OK`) |
| `POST /api/projects/{projectId}/team-formation/composition` | Evaluate collective skill coverage & workload of proposed members | `TeamCompositionRequest`: `proposedEmployeeIds`, `requestedTeamSize`, `requiredSkillIds`, `requiredSkillProficiencies` | `TeamCompositionEvaluation` (`200 OK`) |
| `POST /api/projects/{projectId}/team-formation/select` | Compute deterministic team selection balancing coverage, workload & availability | `TeamSelectionRequest`: `requestedTeamSize`, `requiredSkillIds`, `requiredSkillProficiencies`, `maximumCandidatesToEvaluate` | `TeamSelectionResult` (`200 OK`) |

---

## 10. Task Matching, Suitability, Risk, Rebalance & Capacity Intelligence

### Task Skill Matching (`TaskSkillMatchController` — `/api/tasks`)
- `GET /api/tasks/{taskId}/match/my` (`EMPLOYEE` → `200 OK`, self match breakdown)
- `GET /api/tasks/my/matches` (`EMPLOYEE` → `200 OK`; optional `status`, `priority`, `unassignedOnly` (`default=false`), `minMatchPercentage`)
- `GET /api/tasks/{taskId}/match/{employeeId}` and alias `/api/tasks/{taskId}/match/employee/{employeeId}` (`ADMIN` / owning `MANAGER` → `200 OK`)
- `GET /api/tasks/{taskId}/matches` and alias `/api/tasks/{taskId}/match/candidates` (`ADMIN` / owning `MANAGER` → `200 OK`; optional `minMatchPercentage`, `fullyQualifiedOnly`)
- `GET /api/tasks/employee/{employeeId}/matches` (`MANAGER`, `ADMIN` → `200 OK`; optional `status`, `priority`, `unassignedOnly`, `minMatchPercentage`)

### Assignment Suitability (`TaskSuitabilityController` — `/api/tasks`)
- `GET /api/tasks/my/suitability` (`EMPLOYEE`; optional `capacityThreshold=40`, `status`, `priority`, `unassignedOnly=false`, `fullyQualifiedOnly=false`, `availableOnly=false`, `minMatchPercentage`)
- `GET /api/tasks/{taskId}/suitability/my` (`EMPLOYEE`; `capacityThreshold=40`)
- `GET /api/tasks/employee/{employeeId}/suitability` (`MANAGER`, `ADMIN`; `capacityThreshold=40`, `status`, `priority`, `unassignedOnly=false`, `fullyQualifiedOnly=false`, `availableOnly=false`, `minMatchPercentage`)
- `GET /api/tasks/{taskId}/suitability/{employeeId}` (`ADMIN` / managing `MANAGER` → `requireTaskManageAccess`; `capacityThreshold=40`)
- `GET /api/tasks/{taskId}/suitability` and alias `/api/tasks/{taskId}/suitability/candidates` (`ADMIN` / managing `MANAGER`; `capacityThreshold=40`, `availableOnly=false`, `fullyQualifiedOnly=false`, `minMatchPercentage`)

### Delivery Risk & Remediation (`TaskDeliveryRiskController`, `TaskDeliveryRiskRemediationController` — `/api/tasks`)
All **Manager (scoped to managed projects) or ADMIN (system-wide)**:
- `GET /api/tasks/delivery-risk` (params: `riskLevel`, `priority`, `assigned`, `capacityThreshold=40`, `imminentDueDays=3`)
- `GET /api/tasks/delivery-risk/summary` (params: `capacityThreshold=40`, `imminentDueDays=3`)
- `GET /api/tasks/{taskId}/delivery-risk` (params: `capacityThreshold=40`, `imminentDueDays=3`)
- `GET /api/tasks/delivery-risk/remediation` (params: `riskLevel`, `remediationStrategy`, `capacityThreshold=40`, `imminentDueDays=3`, `maxOptionsPerTask=3`)
- `GET /api/tasks/{taskId}/delivery-risk/remediation` (`requireTaskManageAccess`; params: `capacityThreshold=40`, `imminentDueDays=3`, `maxOptionsPerTask=3`)
- `GET /api/tasks/{taskId}/delivery-risk/simulate` (`requireTaskManageAccess`; required `targetEmployeeId`, optional `sourceEmployeeId`, `capacityThreshold=40`, `imminentDueDays=3`)

### Task Rebalance & Skill Coverage (`TaskRebalanceController`, `TaskSkillCoverageController` — `/api/tasks`)
All **`MANAGER` / `ADMIN`**:
- `GET /api/tasks/{taskId}/reassignment-candidates` (`requireTaskManageAccess`; `capacityThreshold=40`, `availableOnly=false`, `fullyQualifiedOnly=false`, `minMatchPercentage`)
- `GET /api/tasks/employee/{employeeId}/rebalance-recommendations` (`capacityThreshold=40`, `maxCandidatesPerTask=3`)
- `GET /api/tasks/rebalance/overloaded` (`capacityThreshold=40`, `maxCandidatesPerTask=3`)
- `GET /api/tasks/skills/coverage` (`capacityThreshold=40`, optional `coverageStatus`)
- `GET /api/tasks/skills/coverage/summary` (`capacityThreshold=40`)
- `GET /api/tasks/skills/coverage/{skillId}` (`capacityThreshold=40`)
- `GET /api/tasks/unstaffable` (optional `priority`)

### Workforce Capacity Forecast & Workload (`WorkforceCapacityForecastController` `/api/tasks`, `WorkloadController` `/api/workload`)
- `GET /api/tasks/capacity/forecast` (`MANAGER`, `ADMIN`; `capacityThreshold=40`, optional `burnoutRisk`, `horizon`)
- `GET /api/tasks/capacity/forecast/summary` (`MANAGER`, `ADMIN`; `capacityThreshold=40`)
- `GET /api/tasks/employee/{employeeId}/capacity/forecast` (`MANAGER`, `ADMIN`; `capacityThreshold=40`)
- `GET /api/tasks/my/capacity/forecast` (`EMPLOYEE`? Check: permitted via `.requestMatchers(HttpMethod.GET, "/api/tasks/**").hasAnyRole("EMPLOYEE", "MANAGER", "ADMIN")` using authenticated caller's `userId`; `capacityThreshold=40`)
- `GET /api/workload/employees` (`MANAGER`, `ADMIN`)
- `GET /api/workload/employees/{employeeId}` (`MANAGER`, `ADMIN`)
- `GET /api/workload/employees/{employeeId}/projection?additionalHours=0.0` (`MANAGER`, `ADMIN`; requires `additionalHours >= 0.0`)
- `GET /api/workload/employees/availability` (`MANAGER`, `ADMIN`)
- `GET /api/workload/employees/{employeeId}/availability` (`MANAGER`, `ADMIN`)
- `GET /api/workload/employees/{employeeId}/availability/projection?additionalHours=0.0` (`MANAGER`, `ADMIN`; requires `additionalHours >= 0.0`)
- `GET /api/workload/projects/{projectId}/employees/availability` (`MANAGER`, `ADMIN`)

---

## 11. Analytics & Notifications

### Operational Analytics (`AnalyticsController` — `/api/analytics`)

| Method & Path | Role | Parameters | Purpose |
| :--- | :--- | :--- | :--- |
| `GET /api/analytics/overview` | `HR`, `MANAGER`, `ADMIN` | None | Combined workforce, job, application, project, task & workload snapshot |
| `GET /api/analytics/workforce` | `HR`, `ADMIN` | None | Role and skill workforce metrics |
| `GET /api/analytics/jobs` | `HR`, `ADMIN` | None | Open/closed/draft job distribution |
| `GET /api/analytics/applications` | `HR`, `ADMIN` | Optional `jobId` | Application funnel counts |
| `GET /api/analytics/projects` | `MANAGER`, `ADMIN` | None | Project status & staffing metrics |
| `GET /api/analytics/tasks` | `MANAGER`, `ADMIN` | Optional `projectId` | Task completion & priority metrics |
| `GET /api/analytics/workload` | `MANAGER`, `ADMIN` | Optional `projectId` | Aggregate workload utilization |

### Notifications (`NotificationController` — `/api/notifications`)
All endpoints require authentication and are strictly scoped to `recipient_user_id == caller.id` (cross-user access returns `403`/`404`).
- `GET /api/notifications` (optional `page` `>=0`, `size` `1..100`) → `Page<NotificationResponse>`
- `GET /api/notifications/unread` (optional `page`, `size`) → `Page<NotificationResponse>`
- `GET /api/notifications/unread/count` → `UnreadNotificationCountResponse`
- `PATCH /api/notifications/{notificationId}/read` → marks notification read (`200 OK`)
- `PATCH /api/notifications/read-all` → marks all caller notifications read (`200 OK`)

---

## 12. Administrative User Management

Controller: `AdminUserController` (`/api/admin/users`) — **`ADMIN` role strictly (`403` for all other roles)**.

| Method & Path | Purpose | Parameters / Body | Rules & Errors |
| :--- | :--- | :--- | :--- |
| `GET /api/admin/users` | Paginated user directory | Optional `search`, `role`, `enabled`, `status` (`ACTIVE`/`DEACTIVATED`/`INACTIVE`), `page` (`0`), `size` (`10`, `1..100`), `sort` (`id,asc`; allowlist: `id`, `email`, `role`, `enabled`, `createdAt`, `updatedAt`) | `200 OK` (`Page<AdminUserSummaryResponse>`); `400` on invalid sort/page |
| `GET /api/admin/users/{id}` | Inspect user account details | Path `id` | `200 OK` (`AdminUserDetailsResponse`); `404` if missing |
| `PUT /api/admin/users/{id}/role` | Change target user's role | `AdminRoleUpdateRequest`: `{"role": "MANAGER"}` | `200 OK`; prevents self-demotion from `ADMIN` (`409`/`400`) |
| `PUT /api/admin/users/{id}/status` | Enable or deactivate account | `AdminUserStatusUpdateRequest`: `{"enabled": false}` | `200 OK`; prevents self-deactivation (`409`/`400`) |
