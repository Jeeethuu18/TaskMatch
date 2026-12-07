# TaskMatch Frontend Foundation (Stage 11.1)

TaskMatch frontend built with **React**, **JavaScript**, **Vite**, and **Tailwind CSS**. Designed to integrate with the TaskMatch Spring Boot REST backend.

---

## 1. Prerequisites

* **Node.js**: v18+ (tested with v20.x / v24.x)
* **npm**: v9+ (tested with v10.x / v11.x)
* **Spring Boot Backend**: Running on port `8080` (Java 21, PostgreSQL)

---

## 2. Environment Configuration

Create a `.env` file in the `frontend/` directory (or copy from `.env.example`):

```bash
cp .env.example .env
```

Default configuration:

```env
# Backend API Base URL
VITE_API_BASE_URL=http://localhost:8080
```

> **Note**: `VITE_*` environment variables are client-visible in Vite. Never store database passwords or JWT signing keys in frontend environment files.

---

## 3. Installation

From the `frontend/` directory:

```bash
npm install
```

---

## 4. How to Start the Frontend

Development mode with Hot Module Replacement (HMR):

```bash
npm run dev
```

The frontend will run at:
**http://localhost:5173**

Production build and preview:

```bash
npm run build
npm run preview
```

---

## 5. Folder Structure

```text
frontend/
├── index.html                 # Single page application HTML entry
├── package.json               # Dependencies and scripts (React, Vite, Tailwind CSS)
├── postcss.config.js          # PostCSS configuration for Tailwind CSS
├── tailwind.config.js         # Tailwind CSS theme and content matching
├── vite.config.js             # Vite configuration with React plugin and /api proxy
├── .env                       # Local environment variables
├── .env.example               # Example environment template
├── README.md                  # Frontend documentation
└── src/
    ├── main.jsx               # React application entry point (StrictMode mount)
    ├── App.jsx                # Root routing and context provider
    ├── index.css              # Global styles and Tailwind CSS directives
    ├── assets/                # Static assets (images, SVGs)
    ├── components/            # Reusable UI components
    │   ├── Button.jsx         # Accessible button with variants and loading state
    │   ├── Loading.jsx        # Spinner and loading state indicator
    │   └── ErrorMessage.jsx   # Error alert banner with retry/dismiss
    ├── context/               # React Context providers
    │   └── AuthContext.jsx    # Foundation for JWT authentication (Stage 11.2)
    ├── hooks/                 # Custom React hooks
    │   └── useFetch.js        # Declarative Fetch API hook
    ├── layouts/               # Page layout shells
    │   ├── PublicLayout.jsx   # Public navigation header and footer
    │   └── AppLayout.jsx      # Authenticated application shell
    ├── pages/                 # Route page components
    │   ├── HomePage.jsx       # Landing page with live backend health checker
    │   ├── LoginPage.jsx      # Login placeholder (Stage 11.2)
    │   └── RegisterPage.jsx   # Registration placeholder (Stage 11.2)
    ├── services/              # API and HTTP services
    │   └── api.js             # Reusable Fetch API wrapper with VITE_API_BASE_URL
    └── utils/                 # General utility functions
        └── formatters.js      # Date, role, and percentage formatters
```

---

## 6. Backend Integration & CORS

* **Base URL**: Managed centrally via `VITE_API_BASE_URL` in `src/services/api.js`.
* **Proxy**: `vite.config.js` proxies `/api` calls directly to `http://localhost:8080` during local development.
* **CORS**: Spring Boot backend allows `http://localhost:5173` origins for authenticated requests.

---

## 7. Tailwind CSS Setup

* Configured via `tailwind.config.js` scanning `index.html` and `src/**/*.{js,jsx}`.
* Directives imported in `src/index.css`:
  ```css
  @tailwind base;
  @tailwind components;
  @tailwind utilities;
  ```
* Custom brand color palette (`brand-50` through `brand-900`) extended for TaskMatch visual identity.

---

## 8. Authenticated Application Shell & Dashboards (Stage 11.3)

* **Application Shell (`AppLayout.jsx`)**: Responsive multi-role layout providing persistent desktop sidebar, slide-over mobile drawer, sticky topbar with session controls, and fluid workspace containers.
* **Responsive Navigation**:
  - **Desktop**: Persistent 64-width sidebar (`Sidebar.jsx`) with active route highlighting and role badge.
  - **Mobile**: Responsive overlay drawer (`MobileSidebar.jsx`) toggled via topbar hamburger button. Automatically dismisses on navigation or backdrop click.
* **Centralized Role-Aware Navigation (`navigation.js`)**: Configures navigation links per user role (`CANDIDATE`, `EMPLOYEE`, `HR`, `MANAGER`, `ADMIN`), ready for future feature expansion.
* **Reusable UI Components (`src/components/ui/`)**:
  - `StatCard.jsx`: Metric cards supporting title, value, badge, icon, description, and loading skeletons.
  - `LoadingState.jsx`: Accessible loading indicator with `role="status"` and polite aria live updates.
  - `EmptyState.jsx`: Clean empty placeholder with custom icon and action slots.
  - `ErrorState.jsx`: Actionable alert state with retry triggers.
  - `PageContainer.jsx` & `PageHeader.jsx`: Standardized padding, widths, titles, and action slots.
* **Role Dashboard Foundations (`src/pages/`)**:
  - `/candidate` → `CandidateDashboard.jsx`: Application and opportunity placeholder metrics.
  - `/employee` → `EmployeeDashboard.jsx`: Task assignment and workload capacity placeholder metrics.
  - `/hr` → `HRDashboard.jsx`: Job posting, applicant pipeline, and headcount placeholder metrics.
  - `/manager` → `ManagerDashboard.jsx`: Project delivery, task allocation, and risk metrics.
  - `/admin` → `AdminDashboard.jsx`: Platform users, service status, and audit metrics.

---

## 9. Profile Management (Stage 11.4)

* **Access**: Available to authenticated users with `CANDIDATE` or `EMPLOYEE` roles via `/profile`.
* **Endpoints Integrated**:
  - `GET /api/profile`: Retrieve user profile (404 handled gracefully when uninitialized).
  - `POST /api/profile`: Initialize empty profile on first creation.
  - `PUT /api/profile/basic`: Update personal contact information (`firstName`, `lastName`, `phone`, `location`, `bio`).
  - `PUT /api/profile/professional`: Update career background (`currentJobTitle`, `yearsOfExperience`, `education`).
  - `GET /api/profile/skills`: List verified user skills and proficiency ratings.
  - `POST /api/profile/skills`: Register a skill by numeric ID with proficiency (1–5).
  - `PUT /api/profile/skills/{skillId}`: Update proficiency level (1–5).
  - `DELETE /api/profile/skills/{skillId}`: Remove a skill from the profile.
* **Components (`src/components/profile/`)**:
  - `ProfileHeader.jsx`: Avatar badge, user email, job title, and quick metadata chips.
  - `BasicInfoForm.jsx`: Responsive form with validation for name, phone, location, and bio.
  - `ProfessionalInfoForm.jsx`: Form with validation for job title, non-negative experience, and education.
  - `SkillsSection.jsx`: Technical skill inventory with 5-tier visual proficiency meters, inline editing, and deletion.
* **Page (`src/pages/profile/ProfilePage.jsx`)**:
  - Coordinates concurrent fetching of profile and skills.
  - Gracefully prompts uninitialized profiles with one-click initialization.
  - Toggles inline editing for basic and professional cards.
  - Surfaces success notifications upon saving changes.

---

## 10. Job Management & Candidate Applications (Stage 11.5)

* **Access & Role Permissions**:
  - **CANDIDATE**: Browse jobs (`/jobs`), view details (`/jobs/:jobId`), submit applications, view my applications (`/applications`), and withdraw active applications.
  - **HR & MANAGER**: View jobs (`/jobs`), create jobs (`/jobs/new`), edit jobs (`/jobs/:jobId/edit`), and execute status lifecycle transitions (`/open`, `/close`).
  - **EMPLOYEE & ADMIN**: Read-only job exploration where authenticated; candidate application and management actions remain hidden.
* **Endpoints Integrated**:
  - `GET /api/jobs`: Retrieve all job vacancies.
  - `GET /api/jobs/{jobId}`: Retrieve single job details.
  - `GET /api/jobs/filter?status=...&employmentType=...`: Backend filtering by status (`OPEN`, `CLOSED`, `DRAFT`) and employment type (`FULL_TIME`, `PART_TIME`, `CONTRACT`, `INTERNSHIP`, `FREELANCE`).
  - `POST /api/jobs`: Create job vacancy (HR / MANAGER).
  - `PUT /api/jobs/{jobId}`: Update job vacancy (HR / MANAGER).
  - `PUT /api/jobs/{jobId}/open`: Publish/reopen vacancy (HR / MANAGER).
  - `PUT /api/jobs/{jobId}/close`: Close vacancy (HR / MANAGER).
  - `POST /api/applications`: Submit application with `{ jobId }` (CANDIDATE).
  - `GET /api/applications/my`: List candidate's submitted applications (CANDIDATE).
  - `GET /api/applications/my/job/{jobId}`: Check candidate's application for a specific job (CANDIDATE).
  - `PUT /api/applications/{applicationId}/withdraw`: Withdraw application in `APPLIED`, `UNDER_REVIEW`, or `SHORTLISTED` status (CANDIDATE).
* **Components**:
  - `JobCard.jsx`: Vacancy card with status badge, employment type, location, description excerpt, and action triggers.
  - `JobFilters.jsx`: Filter dropdowns for job status and employment type.
  - `JobStatusBadge.jsx`: Color-coded badge for `OPEN`, `CLOSED`, and `DRAFT` statuses.
  - `JobForm.jsx`: Controlled form for creating and updating jobs with validation matching backend rules.
  - `ApplicationCard.jsx`: Displays submission status, timestamps, view job link, and withdraw action.
  - `ApplicationStatusBadge.jsx`: Visual badge for `APPLIED`, `UNDER_REVIEW`, `SHORTLISTED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`.
* **Pages**:
  - `/jobs` (`JobsPage.jsx`): Job directory with filters and "+ Create Job Vacancy" action for HR/Manager.
  - `/jobs/:jobId` (`JobDetailsPage.jsx`): Detailed position overview, candidate application flow, and manager lifecycle controls.
  - `/jobs/new` (`CreateJobPage.jsx`): Vacancy creation form for HR and Manager.
  - `/jobs/:jobId/edit` (`EditJobPage.jsx`): Vacancy editing form for HR and Manager.
  - `/applications` (`MyApplicationsPage.jsx`): Candidate portal for tracking active submissions and withdrawing.

---

## 11. Projects & Tasks UI (Stage 11.6)

* **Access & Role Permissions**:
  - **EMPLOYEE**:
    - View enrolled workforce projects via `/projects` (`GET /api/projects/my`).
    - View project overview, details, and task lists (`GET /api/projects/:id`, `GET /api/projects/:id/members`, `GET /api/projects/:id/tasks`).
    - Personal task management via `/tasks/my` (`GET /api/tasks/my`, `PUT /api/tasks/my/:taskId/status`).
    - Task execution progress logging via `/tasks/:taskId` (`PUT /api/tasks/:taskId/execution`).
  - **HR & MANAGER**:
    - Project management (`/projects`, `/projects/new`, `/projects/:projectId`, `/projects/:projectId/edit`): CRUD operations, lifecycle status transitions (`PUT /api/projects/:id/status`), and project overview metrics (`GET /api/projects/:id/overview`).
    - Project staffing (`/projects/:projectId` Team Members tab): Add members (`POST /api/projects/:id/members`), update membership roles (`PUT /api/projects/:id/members/:mid`), and remove members (`DELETE /api/projects/:id/members/:mid`).
    - Task management (`/tasks`, `/projects/:projectId/tasks/new`, `/tasks/:taskId`, `/tasks/:taskId/edit`): CRUD operations, status updates, and execution tracking.
    - Task assignments (`/tasks/:taskId` Assignees section): Delegate tasks to employees (`POST /api/task-assignments`) and unassign (`DELETE /api/task-assignments/task/:taskId/employee/:employeeId`).
  - **ADMIN**:
    - Full project lifecycle management, operational overview inspection, project membership management, task execution updates, and project task creation.
  - **CANDIDATE**:
    - Excluded from workforce project and task operations (protected via `RoleRoute`).

* **Endpoints Integrated**:
  - `GET /api/projects`: List all workforce projects (HR / MANAGER / ADMIN).
  - `GET /api/projects/my`: List projects enrolled by authenticated employee (EMPLOYEE).
  - `GET /api/projects/{id}`: Project details (authenticated).
  - `GET /api/projects/{id}/overview`: Operational view with members & task details (HR / MANAGER / ADMIN).
  - `POST /api/projects`: Create workforce project (HR / MANAGER / ADMIN).
  - `PUT /api/projects/{id}`: Update project metadata (HR / MANAGER / ADMIN).
  - `PUT /api/projects/{id}/status`: Transition project lifecycle status (HR / MANAGER / ADMIN).
  - `DELETE /api/projects/{id}`: Delete project (HR / MANAGER / ADMIN).
  - `GET /api/projects/{id}/members`: List project members (authenticated).
  - `POST /api/projects/{id}/members`: Enroll employee into project (HR / MANAGER / ADMIN).
  - `PUT /api/projects/{id}/members/{membershipId}`: Modify membership role (HR / MANAGER / ADMIN).
  - `DELETE /api/projects/{id}/members/{membershipId}`: Remove member from project (HR / MANAGER / ADMIN).
  - `GET /api/projects/{id}/tasks`: List tasks scoped to a project (authenticated).
  - `POST /api/projects/{id}/tasks`: Create task scoped to a project (HR / MANAGER / ADMIN).
  - `GET /api/tasks`: List all tasks (authenticated).
  - `GET /api/tasks/{taskId}`: Retrieve single task details (authenticated).
  - `GET /api/tasks/filter?status=...&priority=...`: Filter tasks across projects (authenticated).
  - `GET /api/tasks/unassigned`: Retrieve unassigned tasks (authenticated).
  - `POST /api/tasks`: Create task (HR / MANAGER).
  - `PUT /api/tasks/{taskId}`: Update task (HR / MANAGER).
  - `PUT /api/tasks/{taskId}/status`: Update task status (HR / MANAGER).
  - `PUT /api/tasks/{taskId}/execution`: Update execution status & progress percentage (EMPLOYEE / HR / MANAGER / ADMIN).
  - `DELETE /api/tasks/{taskId}`: Delete task (HR / MANAGER).
  - `GET /api/tasks/my`: Retrieve assigned tasks for employee (EMPLOYEE).
  - `PUT /api/tasks/my/{taskId}/status`: Update employee task status (EMPLOYEE).
  - `GET /api/task-assignments/task/{taskId}`: Retrieve task assignees (authenticated).
  - `POST /api/task-assignments`: Assign employee to task (HR / MANAGER).
  - `DELETE /api/task-assignments/task/{taskId}/employee/{employeeId}`: Unassign employee from task (HR / MANAGER).

* **Components Created**:
  - `ProjectCard.jsx`: Displays project status, manager details, dates, description excerpt, and action triggers.
  - `ProjectStatusBadge.jsx`: Color-coded badges for `PLANNING`, `ACTIVE`, `ON_HOLD`, `COMPLETED`, `CANCELLED`.
  - `ProjectMembershipRoleBadge.jsx`: Badges for `LEAD`, `MEMBER`, `CONTRIBUTOR`.
  - `ProjectForm.jsx`: Controlled form for creating and updating projects with field validation.
  - `TaskCard.jsx`: Task card with priority, status, completion progress bar, estimated hours, and due date.
  - `TaskStatusBadge.jsx`: Color-coded badges for `TODO`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`.
  - `TaskPriorityBadge.jsx`: Badges for `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.
  - `TaskForm.jsx`: Form for creating and editing tasks with project scoping.
  - `TaskExecutionModal.jsx`: Interactive modal for logging task progress percentage (0–100%) and lifecycle status.

* **Pages Created**:
  - `/projects` (`ProjectsPage.jsx`): Project directory for HR/Manager/Admin with status filter, or enrolled projects view for employees.
  - `/projects/:projectId` (`ProjectDetailsPage.jsx`): Multi-tab workspace with Overview, Tasks, and Team Members tabs.
  - `/projects/new` (`CreateProjectPage.jsx`): Form to create new workforce project.
  - `/projects/:projectId/edit` (`EditProjectPage.jsx`): Form to edit project milestones and manager.
  - `/projects/:projectId/tasks/new` (`CreateTaskPage.jsx`): Form to create a task for the designated project.
  - `/tasks` (`TasksPage.jsx`): Global task directory with status and priority filter toolbars.
  - `/tasks/my` (`MyTasksPage.jsx`): Employee task workbench with quick execution logging and metric cards.
  - `/tasks/:taskId` (`TaskDetailsPage.jsx`): Task details with timeline, progress bar, assignment controls, and execution logging.
  - `/tasks/:taskId/edit` (`EditTaskPage.jsx`): Form to edit task specifications.

---

## 12. Recommendations & Workforce Intelligence UI (Stage 11.7)

* **Access & Role Permissions**:
  - **HR, MANAGER, ADMIN**:
    - Centralized intelligence hub at `/recommendations` (`RecommendationsPage.jsx`):
      - **Candidate Match tab**: Query and inspect candidate recommendations for any job vacancy using production matching (`CANDIDATE_JOB_MATCH`), experimental KNN ranking (`CANDIDATE_JOB_KNN`), or comparative evaluation.
      - **Task Staffing tab**: Query and inspect recommended employees for any task (`EMPLOYEE_TASK_MATCH`) with one-click assignment to the task.
      - **Recommendation History tab**: Inspect recommendation history audit log across all targets and subjects, filtered by evaluation feedback status (`NONE`, `ACCEPTED`, `REJECTED`, `IGNORED`), with in-place feedback recording modal.
      - **AI Strategy Readiness tab**: Review algorithmic governance readiness assessment for `CANDIDATE_JOB_KNN`, including top candidate agreement, top-K overlap rate, sample sizes, and passed/failed qualitative governance criteria.
      - **Delivery Risk & Health tab**: Portfolio-wide delivery health index, critical/high/medium/low risk breakdown, and operational bottleneck tracking (overdue tasks, unassigned at-risk tasks, overloaded assignees).
    - **Contextual In-Page Integration**:
      - `JobDetailsPage.jsx`: Direct "Recommended Candidates (AI Matching)" section with candidate cards, scores, match explanations, and hub deep-links.
      - `TaskDetailsPage.jsx`: Direct "Delivery Risk Analysis" section (risk level badge, risk factors, suitable candidates count) and "Recommended Assignees (AI Matching)" section with one-click assignment.
  - **EMPLOYEE**:
    - `TaskDetailsPage.jsx`: Contextual "My Task Assignment Suitability" card displaying automated suitability badge (`SUITABLE`, `CAPACITY_CONSTRAINED`, `SKILL_DEFICIENT`), match percentage, qualification status, active weekly hours, and itemized skill breakdown.
  - **CANDIDATE**:
    - Excluded from internal workforce recommendation intelligence (protected via `RoleRoute`).

* **Endpoints Integrated**:
  - `GET /api/recommendations/jobs/{jobId}/candidates`: Standard candidate recommendation engine (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/jobs/{jobId}/candidates/knn`: Experimental KNN candidate ranking engine (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/jobs/{jobId}/candidates/evaluation`: Comparative evaluation of standard vs KNN recommendations (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/readiness`: Algorithmic governance and production readiness evaluation (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/tasks/{taskId}/employees`: Employee task recommendations (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/history`: Historical recommendation records snapshot (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/history/{historyId}`: Single recommendation record (HR / MANAGER / ADMIN).
  - `POST /api/recommendations/history/{historyId}/feedback`: Record user evaluation feedback (`ACCEPTED`, `REJECTED`, `IGNORED`) (HR / MANAGER / ADMIN).
  - `GET /api/recommendations/analytics`: Recommendation evaluation metrics and acceptance rates (HR / MANAGER / ADMIN).
  - `GET /api/tasks/{taskId}/suitability`: Candidate suitability for a task (HR / MANAGER / ADMIN).
  - `GET /api/tasks/{taskId}/suitability/my`: Authenticated employee suitability assessment for a task (EMPLOYEE).
  - `GET /api/tasks/my/suitability`: Authenticated employee suitability assessment across all tasks (EMPLOYEE).
  - `GET /api/tasks/{taskId}/delivery-risk`: Operational task delivery risk analysis (HR / MANAGER / ADMIN).
  - `GET /api/tasks/delivery-risk`: Delivery risk list across active tasks (HR / MANAGER / ADMIN).
  - `GET /api/tasks/delivery-risk/summary`: Workforce portfolio delivery health summary (HR / MANAGER / ADMIN).
  - `GET /api/tasks/{taskId}/delivery-risk/remediation`: Remediation options for at-risk tasks (HR / MANAGER / ADMIN).
  - `GET /api/tasks/{taskId}/match/my`: Employee task skill match details (EMPLOYEE).
  - `GET /api/tasks/{taskId}/match/{employeeId}`: Employee task skill match details (HR / MANAGER / ADMIN).
  - `GET /api/tasks/{taskId}/matches`: Matching employees for a task (HR / MANAGER / ADMIN).
  - `GET /api/workload/employees/{employeeId}`: Workload capacity metrics for an employee (HR / MANAGER / ADMIN).
  - `GET /api/workload/employees`: Bulk workload capacity snapshots (HR / MANAGER / ADMIN).
  - `GET /api/workload/employees/{employeeId}/availability`: Availability status snapshot (HR / MANAGER / ADMIN).
  - `GET /api/workload/employees/availability`: Bulk employee availability snapshots (HR / MANAGER / ADMIN).
  - `GET /api/tasks/skills/coverage`: Skill coverage analysis across tasks (HR / MANAGER / ADMIN).
  - `GET /api/tasks/unstaffable`: Unstaffable tasks detection (HR / MANAGER / ADMIN).

* **Components Created**:
  - `RecommendationScoreBadge.jsx`: Match score percentage badge with color scale (emerald/blue/amber/rose) and progress bar.
  - `RecommendationFeedbackModal.jsx`: Modal for recording feedback decisions (`ACCEPTED`, `REJECTED`, `IGNORED`) with comments.
  - `CandidateRecommendationCard.jsx`: Card rendering candidate recommendations (rank, score, explanation, 5D vector for KNN).
  - `EmployeeRecommendationCard.jsx`: Card rendering employee recommendations (rank, score, explanation, one-click task assignment).
  - `ReadinessCard.jsx`: AI strategy governance card with decision, overlap rate, rank difference, and passed/failed checklist.
  - `DeliveryRiskBadge.jsx`: Color-coded badge for `CRITICAL`, `HIGH`, `MEDIUM`, `LOW` delivery risk.
  - `SuitabilityBadge.jsx`: Color-coded badge for `SUITABLE`, `CAPACITY_CONSTRAINED`, `SKILL_DEFICIENT`, `UNSUITABLE`, `ALREADY_ASSIGNED`.
  - `PortfolioDeliveryHealthSummary.jsx`: Dashboard widget showing portfolio health index and risk breakdown.

* **Pages Created & Updated**:
  - `/recommendations` (`RecommendationsPage.jsx`): Central intelligence hub with multi-tab workbench.
  - `/jobs/:jobId` (`JobDetailsPage.jsx`): Added Recommended Candidates section for HR/Manager/Admin.
  - `/tasks/:taskId` (`TaskDetailsPage.jsx`): Added Delivery Risk, Recommended Employees, and Employee Suitability sections.

---

## 13. Analytics & Notifications UI (Stage 11.8)

* **Access & Role Permissions**:
  - **HR, MANAGER, ADMIN**:
    - Centralized operational analytics dashboard at `/analytics` (`AnalyticsPage.jsx`):
      - **Operational Overview tab**: Aggregated snapshot across all domains: workforce headcount, job postings, candidate applications, project portfolios, task delivery progress, and capacity utilization.
      - **Workforce Headcount tab**: Organization-wide personnel metrics: total users, employees, candidates, HR, managers, admins, and role breakdown with distribution bars.
      - **Jobs & Applications tab**: Job posting statuses (`OPEN`, `DRAFT`, `CLOSED`), application recruitment pipeline stages (`APPLIED`, `UNDER_REVIEW`, `SHORTLISTED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`), average applications per job, and scoped filtering by specific job.
      - **Projects & Tasks tab**: Project lifecycle statuses (`PLANNING`, `ACTIVE`, `ON_HOLD`, `COMPLETED`, `CANCELLED`), task execution statuses (`TODO`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`), task completion rate percentage, overdue task tracking, and scoped filtering by specific project.
      - **Workload & Capacity tab**: Headcount evaluated, available bandwidth, near capacity (80–99%), at capacity (100%), over capacity (>100%), total and average workload hours, available capacity hours, average utilization percentage, capacity status distribution, and scoped filtering by project.
  - **ALL AUTHENTICATED ROLES (CANDIDATE, EMPLOYEE, HR, MANAGER, ADMIN)**:
    - Centralized notifications center at `/notifications` (`NotificationsPage.jsx`):
      - Alert filtering: "All Notifications" vs "Unread Only".
      - "Mark All as Read" bulk workflow.
      - In-place "Mark as Read" action per notification.
      - Formatted notification types: `TASK_ASSIGNED`, `TASK_STATUS_CHANGED`, `PROJECT_MEMBERSHIP_CHANGED`, `APPLICATION_STATUS_CHANGED`, `TEAM_SELECTED`.
      - Pagination controls (page index, total pages, item count).
      - Empty, loading, and error states.
    - **Topbar Notifications Bell Integration**:
      - Responsive notification bell icon in top header (`Topbar.jsx`).
      - Real-time unread count badge indicator.
      - Direct link to `/notifications`.

* **Endpoints Integrated**:
  - `GET /api/analytics/overview`: Aggregate operational telemetry snapshot (HR / MANAGER / ADMIN).
  - `GET /api/analytics/workforce`: Workforce headcount by organizational roles (HR / MANAGER / ADMIN).
  - `GET /api/analytics/jobs`: Job postings and lifecycle status counts (HR / MANAGER / ADMIN).
  - `GET /api/analytics/applications`: Candidate application pipeline metrics with optional `jobId` filter (HR / MANAGER / ADMIN).
  - `GET /api/analytics/projects`: Project portfolio metrics and member density (HR / MANAGER / ADMIN).
  - `GET /api/analytics/tasks`: Task progress metrics and completion rate with optional `projectId` filter (HR / MANAGER / ADMIN).
  - `GET /api/analytics/workload`: Aggregate employee workload and capacity utilization with optional `projectId` filter (HR / MANAGER / ADMIN).
  - `GET /api/notifications`: User notifications list with pagination (Authenticated).
  - `GET /api/notifications/unread`: Unread notifications list with pagination (Authenticated).
  - `GET /api/notifications/unread/count`: Unread notifications count (Authenticated).
  - `PATCH /api/notifications/{notificationId}/read`: Mark notification as read (Authenticated).
  - `PATCH /api/notifications/read-all`: Mark all notifications as read (Authenticated).

* **Components Created & Updated**:
  - `analyticsService.js`: API client connecting to all 7 operational analytics endpoints.
  - `notificationService.js`: API client connecting to all 5 notification foundation endpoints with type constants and formatters.
  - `NotificationItem.jsx`: Reusable card component displaying alert icon, title, message, type badge, formatted timestamp, read/unread badge, and mark-as-read action button.
  - `Topbar.jsx`: Added notification bell with dynamic unread count badge.
  - `Sidebar.jsx`: Added SVG navigation icons for `analytics` and `notifications`.
  - `navigation.js`: Updated navigation items for all 5 roles.
  - `StatCard.jsx`: Added `danger` badge styling for over-capacity and overdue alerts.

* **Pages Created**:
  - `/analytics` (`AnalyticsPage.jsx`): Operational analytics dashboard with 5 domain views and job/project scoping filters.
  - `/notifications` (`NotificationsPage.jsx`): Notification center with tabbed filters, pagination, and bulk read actions.
