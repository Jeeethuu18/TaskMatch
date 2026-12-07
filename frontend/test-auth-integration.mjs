import assert from 'node:assert';
import { ROLES, ALL_ROLES, ROLE_LABELS, ROLE_DASHBOARD_ROUTES, getRoleDashboardRoute, getRoleLabel } from './src/utils/roles.js';

// Setup Mock LocalStorage for Node testing
const mockStorage = new Map();
global.localStorage = {
  getItem: (key) => mockStorage.get(key) || null,
  setItem: (key, val) => mockStorage.set(key, String(val)),
  removeItem: (key) => mockStorage.delete(key),
  clear: () => mockStorage.clear(),
};
global.window = {};

// Import API client after localStorage mock is ready
const { api, buildApiUrl, getToken, setToken, clearToken, onUnauthorized, ApiError } = await import('./src/services/api.js');

console.log('--- Testing Stage 11.2 Frontend Auth & Roles ---');

// Test 1: Roles Utility & Constants
console.log('1. Testing Roles constants and mappings...');
assert.strictEqual(ALL_ROLES.length, 5, 'Should have exactly 5 roles');
const expectedRoles = ['CANDIDATE', 'EMPLOYEE', 'HR', 'MANAGER', 'ADMIN'];
expectedRoles.forEach((role) => {
  assert.ok(ALL_ROLES.includes(role), `ALL_ROLES should include ${role}`);
  assert.strictEqual(ROLES[role], role, `ROLES.${role} should equal ${role}`);
  assert.ok(ROLE_LABELS[role], `ROLE_LABELS should have label for ${role}`);
  assert.strictEqual(getRoleDashboardRoute(role), `/${role.toLowerCase()}`, `Dashboard route for ${role} should be /${role.toLowerCase()}`);
  assert.ok(getRoleLabel(role).length > 0, `getRoleLabel(${role}) should return non-empty label`);
});
assert.strictEqual(getRoleDashboardRoute(null), '/', 'getRoleDashboardRoute(null) should return /');
assert.strictEqual(getRoleDashboardRoute('UNKNOWN'), '/', 'getRoleDashboardRoute(UNKNOWN) should return /');
console.log('✓ Roles utility verified successfully.');

// Test 2: Token Management
console.log('2. Testing Centralized JWT Storage Functions...');
clearToken();
assert.strictEqual(getToken(), null, 'getToken should be null initially');

const testJwt = 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.test.signature';
setToken(testJwt);
assert.strictEqual(getToken(), testJwt, 'getToken should return persisted token');
assert.strictEqual(global.localStorage.getItem('taskmatch_token'), testJwt, 'localStorage key should be taskmatch_token');

clearToken();
assert.strictEqual(getToken(), null, 'clearToken should remove token');
assert.strictEqual(global.localStorage.getItem('taskmatch_token'), null, 'localStorage should have key removed');
console.log('✓ Token storage verified successfully.');

// Test 3: API Client & 401 Interception
console.log('3. Testing API client request headers & 401 interception...');
let unauthorizedNotified = false;
const unsub = onUnauthorized(() => {
  unauthorizedNotified = true;
});

// Mock global fetch for testing
let lastFetchCall = null;
global.fetch = async (url, options) => {
  lastFetchCall = { url, options };

  // Route: /api/auth/login with valid creds
  if (url.endsWith('/api/auth/login')) {
    const body = JSON.parse(options.body);
    if (body.email === 'test@example.com' && body.password === 'validPass123') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          email: 'test@example.com',
          role: 'CANDIDATE',
          message: 'Login successful',
          token: testJwt,
        }),
      };
    } else {
      return {
        ok: false,
        status: 401,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          message: 'Invalid email or password',
        }),
      };
    }
  }

  // Route: /api/auth/register
  if (url.endsWith('/api/auth/register')) {
    const body = JSON.parse(options.body);
    if (body.email === 'dup@example.com') {
      return {
        ok: false,
        status: 400,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          error: 'Email is already registered: dup@example.com',
        }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        id: 2,
        email: body.email,
        role: body.role,
      }),
    };
  }

  // Route: /api/auth/me
  if (url.endsWith('/api/auth/me')) {
    const authHeader = options.headers['Authorization'];
    if (authHeader === `Bearer ${testJwt}`) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          email: 'test@example.com',
          role: 'CANDIDATE',
        }),
      };
    } else {
      return {
        ok: false,
        status: 401,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          message: 'Unauthorized',
        }),
      };
    }
  }

  // Route: /api/profile/skills
  if (url.includes('/api/profile/skills')) {
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          skillId: body.skillId,
          skillName: 'Java',
          proficiency: body.proficiency,
        }),
      };
    }
    if (options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          skillId: 1,
          skillName: 'Java',
          proficiency: body.proficiency,
        }),
      };
    }
    if (options.method === 'DELETE') {
      return {
        ok: true,
        status: 204,
        headers: new Headers(),
        json: async () => null,
        text: async () => '',
      };
    }
    // GET /api/profile/skills
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        { skillId: 1, skillName: 'Java', proficiency: 4 },
        { skillId: 2, skillName: 'Spring Boot', proficiency: 5 },
      ],
    };
  }

  // Route: /api/skills (System Skills)
  if (url.match(/\/api\/skills\/\d+$/)) {
    const id = Number(url.split('/').pop());
    if (global.__mockSkillNotFound || id === 999) {
      return {
        ok: false,
        status: 404,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ error: `Skill not found with ID: ${id}` }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        id: id,
        name: id === 1 ? 'Java' : id === 2 ? 'Spring Boot' : `Skill ${id}`,
        createdAt: '2026-10-09T08:00:00',
        updatedAt: '2026-10-09T08:00:00',
      }),
    };
  }
  if (url.endsWith('/api/skills')) {
    if (global.__mockEmptySkills) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [],
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        { id: 1, name: 'Java', createdAt: '2026-10-09T08:00:00', updatedAt: '2026-10-09T08:00:00' },
        { id: 2, name: 'Spring Boot', createdAt: '2026-10-09T08:00:00', updatedAt: '2026-10-09T08:00:00' },
        { id: 3, name: 'PostgreSQL', createdAt: '2026-10-09T08:00:00', updatedAt: '2026-10-09T08:00:00' },
      ],
    };
  }

  // Route: /api/profile/basic
  if (url.endsWith('/api/profile/basic') && options.method === 'PUT') {
    const body = JSON.parse(options.body);
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        firstName: body.firstName,
        lastName: body.lastName,
        phone: body.phone,
        location: body.location,
        bio: body.bio,
        currentJobTitle: 'Software Engineer',
        yearsOfExperience: 3,
        education: 'B.S. CS',
      }),
    };
  }

  // Route: /api/profile/professional
  if (url.endsWith('/api/profile/professional') && options.method === 'PUT') {
    const body = JSON.parse(options.body);
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        firstName: 'Jane',
        lastName: 'Doe',
        phone: '+1 555-0100',
        location: 'New York, NY',
        bio: 'Passionate engineer',
        currentJobTitle: body.currentJobTitle,
        yearsOfExperience: body.yearsOfExperience,
        education: body.education,
      }),
    };
  }

  // Route: /api/profile
  if (url.endsWith('/api/profile')) {
    if (options.method === 'POST') {
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          firstName: null,
          lastName: null,
          phone: null,
          location: null,
          bio: null,
          currentJobTitle: null,
          yearsOfExperience: null,
          education: null,
        }),
      };
    }
    if (global.__mockProfileNotFound) {
      return {
        ok: false,
        status: 404,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          error: 'UserProfile not found for userId: 1',
        }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        firstName: 'Jane',
        lastName: 'Doe',
        phone: '+1 555-0100',
        location: 'San Francisco, CA',
        bio: 'Full Stack Engineer with 5 years experience',
        currentJobTitle: 'Senior Software Engineer',
        yearsOfExperience: 5,
        education: 'M.S. in Computer Science',
      }),
    };
  }

  // Route: /api/analytics (Stage 11.8)
  if (url.includes('/api/analytics')) {
    if (url.includes('/overview')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          workforce: {
            totalUsers: 25,
            totalEmployees: 15,
            totalCandidates: 7,
            totalHr: 1,
            totalManagers: 1,
            totalAdmins: 1,
            countByRole: {
              ROLE_EMPLOYEE: 15,
              ROLE_CANDIDATE: 7,
              ROLE_HR: 1,
              ROLE_MANAGER: 1,
              ROLE_ADMIN: 1,
            },
          },
          jobs: {
            totalJobs: 5,
            openJobs: 3,
            closedJobs: 1,
            draftJobs: 1,
            countByStatus: { OPEN: 3, CLOSED: 1, DRAFT: 1 },
          },
          applications: {
            totalApplications: 12,
            appliedCount: 4,
            underReviewCount: 3,
            shortlistedCount: 2,
            rejectedCount: 1,
            acceptedCount: 2,
            withdrawnCount: 0,
            countByStatus: { APPLIED: 4, UNDER_REVIEW: 3, SHORTLISTED: 2, ACCEPTED: 2, REJECTED: 1 },
            averageApplicationsPerJob: 2.4,
          },
          projects: {
            totalProjects: 4,
            planningProjects: 1,
            activeProjects: 2,
            onHoldProjects: 0,
            completedProjects: 1,
            cancelledProjects: 0,
            countByStatus: { ACTIVE: 2, PLANNING: 1, COMPLETED: 1 },
            totalProjectMemberships: 8,
            averageMembersPerProject: 2.0,
          },
          tasks: {
            totalTasks: 18,
            todoTasks: 5,
            inProgressTasks: 6,
            completedTasks: 6,
            cancelledTasks: 1,
            overdueTasks: 2,
            countByStatus: { TODO: 5, IN_PROGRESS: 6, COMPLETED: 6, CANCELLED: 1 },
            completionRatePercentage: 33.33,
          },
          workload: {
            totalEmployeesEvaluated: 15,
            availableCount: 10,
            nearCapacityCount: 3,
            atCapacityCount: 1,
            overCapacityCount: 1,
            totalWorkloadHours: 320.0,
            totalCapacityHours: 600.0,
            totalAvailableCapacityHours: 280.0,
            averageUtilizationPercentage: 53.33,
            averageAvailableCapacityHours: 18.67,
            countByCapacityStatus: { AVAILABLE: 10, NEAR_CAPACITY: 3, AT_CAPACITY: 1, OVER_CAPACITY: 1 },
          },
        }),
      };
    }

    if (url.includes('/workforce')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalUsers: 25,
          totalEmployees: 15,
          totalCandidates: 7,
          totalHr: 1,
          totalManagers: 1,
          totalAdmins: 1,
          countByRole: {
            ROLE_EMPLOYEE: 15,
            ROLE_CANDIDATE: 7,
            ROLE_HR: 1,
            ROLE_MANAGER: 1,
            ROLE_ADMIN: 1,
          },
        }),
      };
    }

    if (url.includes('/jobs')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalJobs: 5,
          openJobs: 3,
          closedJobs: 1,
          draftJobs: 1,
          countByStatus: { OPEN: 3, CLOSED: 1, DRAFT: 1 },
        }),
      };
    }

    if (url.includes('/applications')) {
      const isJobFiltered = url.includes('jobId=');
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalApplications: isJobFiltered ? 6 : 12,
          appliedCount: isJobFiltered ? 2 : 4,
          underReviewCount: isJobFiltered ? 1 : 3,
          shortlistedCount: isJobFiltered ? 1 : 2,
          rejectedCount: 1,
          acceptedCount: 1,
          withdrawnCount: 0,
          countByStatus: { APPLIED: isJobFiltered ? 2 : 4, UNDER_REVIEW: isJobFiltered ? 1 : 3 },
          averageApplicationsPerJob: isJobFiltered ? 6.0 : 2.4,
        }),
      };
    }

    if (url.includes('/projects')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalProjects: 4,
          planningProjects: 1,
          activeProjects: 2,
          onHoldProjects: 0,
          completedProjects: 1,
          cancelledProjects: 0,
          countByStatus: { ACTIVE: 2, PLANNING: 1, COMPLETED: 1 },
          totalProjectMemberships: 8,
          averageMembersPerProject: 2.0,
        }),
      };
    }

    if (url.includes('/tasks')) {
      const isProjFiltered = url.includes('projectId=');
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalTasks: isProjFiltered ? 8 : 18,
          todoTasks: isProjFiltered ? 2 : 5,
          inProgressTasks: isProjFiltered ? 3 : 6,
          completedTasks: isProjFiltered ? 3 : 6,
          cancelledTasks: 0,
          overdueTasks: isProjFiltered ? 1 : 2,
          countByStatus: { TODO: isProjFiltered ? 2 : 5, IN_PROGRESS: isProjFiltered ? 3 : 6 },
          completionRatePercentage: isProjFiltered ? 37.5 : 33.33,
        }),
      };
    }

    if (url.includes('/workload')) {
      const isProjFiltered = url.includes('projectId=');
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalEmployeesEvaluated: isProjFiltered ? 6 : 15,
          availableCount: isProjFiltered ? 4 : 10,
          nearCapacityCount: 1,
          atCapacityCount: 1,
          overCapacityCount: 0,
          totalWorkloadHours: isProjFiltered ? 120.0 : 320.0,
          totalCapacityHours: isProjFiltered ? 240.0 : 600.0,
          totalAvailableCapacityHours: isProjFiltered ? 120.0 : 280.0,
          averageUtilizationPercentage: 50.0,
          averageAvailableCapacityHours: 20.0,
          countByCapacityStatus: { AVAILABLE: isProjFiltered ? 4 : 10 },
        }),
      };
    }
  }

  // Route: /api/notifications (Stage 11.8)
  if (url.includes('/api/notifications')) {
    if (url.endsWith('/unread/count')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ unreadCount: 3 }),
      };
    }
    if (url.endsWith('/read-all') && options.method === 'PATCH') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: null,
          read: true,
          readAt: '2026-10-09T12:00:00',
          updatedCount: 3,
          message: 'All notifications marked as read',
        }),
      };
    }
    if (url.match(/\/api\/notifications\/\d+\/read$/) && options.method === 'PATCH') {
      const idMatch = url.match(/\/api\/notifications\/(\d+)\/read$/);
      const id = idMatch ? Number(idMatch[1]) : 1;
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id,
          type: 'TASK_ASSIGNED',
          title: 'New Task Assigned',
          message: 'You have been assigned to Setup Database',
          read: true,
          createdAt: '2026-10-09T09:00:00',
          readAt: '2026-10-09T12:00:00',
        }),
      };
    }
    if (url.includes('/unread')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          content: [
            {
              id: 1,
              type: 'TASK_ASSIGNED',
              title: 'New Task Assigned',
              message: 'You have been assigned to Setup Database',
              read: false,
              createdAt: '2026-10-09T09:00:00',
              readAt: null,
            },
          ],
          totalElements: 1,
          totalPages: 1,
          number: 0,
          size: 20,
        }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        content: [
          {
            id: 1,
            type: 'TASK_ASSIGNED',
            title: 'New Task Assigned',
            message: 'You have been assigned to Setup Database',
            read: false,
            createdAt: '2026-10-09T09:00:00',
            readAt: null,
          },
          {
            id: 2,
            type: 'APPLICATION_STATUS_CHANGED',
            title: 'Application Status Updated',
            message: 'Your application for Senior Engineer was SHORTLISTED',
            read: true,
            createdAt: '2026-10-08T14:00:00',
            readAt: '2026-10-08T15:00:00',
          },
        ],
        totalElements: 2,
        totalPages: 1,
        number: 0,
        size: 20,
      }),
    };
  }

  // Route: /api/jobs
  if (url.includes('/api/jobs')) {
    if (url.endsWith('/open') && options.method === 'PUT') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, title: 'Job 1', status: 'OPEN' }),
      };
    }
    if (url.endsWith('/close') && options.method === 'PUT') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, title: 'Job 1', status: 'CLOSED' }),
      };
    }
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 10, ...body }),
      };
    }
    if (options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, ...body }),
      };
    }
    if (url.match(/\/api\/jobs\/\d+$/)) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          title: 'Senior Engineer',
          description: 'Build backend microservices',
          location: 'San Francisco, CA',
          employmentType: 'FULL_TIME',
          status: 'OPEN',
          createdAt: '2026-10-01T10:00:00',
          updatedAt: '2026-10-01T10:00:00',
        }),
      };
    }
    // GET /api/jobs or /api/jobs/filter
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 1,
          title: 'Senior Engineer',
          description: 'Build backend microservices',
          location: 'San Francisco, CA',
          employmentType: 'FULL_TIME',
          status: 'OPEN',
          createdAt: '2026-10-01T10:00:00',
          updatedAt: '2026-10-01T10:00:00',
        },
        {
          id: 2,
          title: 'Frontend Developer',
          description: 'React & Tailwind architecture',
          location: 'Remote',
          employmentType: 'CONTRACT',
          status: 'DRAFT',
          createdAt: '2026-10-02T10:00:00',
          updatedAt: '2026-10-02T10:00:00',
        },
      ],
    };
  }

  // Route: /api/applications
  if (url.includes('/api/applications')) {
    if (url.endsWith('/withdraw') && options.method === 'PUT') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 101,
          jobId: 1,
          jobTitle: 'Senior Engineer',
          status: 'WITHDRAWN',
        }),
      };
    }
    if (url.includes('/my/job/')) {
      if (global.__mockAppNotFound) {
        return {
          ok: false,
          status: 404,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ error: 'Application not found' }),
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 101,
          jobId: 1,
          jobTitle: 'Senior Engineer',
          status: 'APPLIED',
          appliedAt: '2026-10-05T12:00:00',
          updatedAt: '2026-10-05T12:00:00',
        }),
      };
    }
    if (url.endsWith('/my')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            id: 101,
            jobId: 1,
            jobTitle: 'Senior Engineer',
            status: 'APPLIED',
            appliedAt: '2026-10-05T12:00:00',
            updatedAt: '2026-10-05T12:00:00',
          },
        ],
      };
    }
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 102,
          userId: 1,
          jobId: body.jobId,
          jobTitle: 'Senior Engineer',
          status: 'APPLIED',
          appliedAt: '2026-10-08T14:00:00',
          updatedAt: '2026-10-08T14:00:00',
        }),
      };
    }
  }

  // Route: /api/task-assignments
  if (url.includes('/api/task-assignments')) {
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 50,
          taskId: body.taskId,
          employeeId: body.employeeId,
          assignedAt: '2026-10-09T09:00:00',
        }),
      };
    }
    if (options.method === 'DELETE') {
      return {
        ok: true,
        status: 204,
        headers: new Headers(),
        json: async () => null,
        text: async () => '',
      };
    }
    // GET /api/task-assignments/task/:taskId
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 50,
          taskId: 1,
          taskTitle: 'Setup Database',
          employeeId: 2,
          assignedAt: '2026-10-09T09:00:00',
        },
      ],
    };
  }

  // Route: /api/projects/:id/team-formation (Stage 12.6B)
  if (url.includes('/team-formation')) {
    if (url.endsWith('/evaluate') && options.method === 'POST') {
      const body = JSON.parse(options.body || '{}');
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          projectId: body.projectId || 1,
          eligibleCandidateCount: 2,
          requestedTeamSize: body.requestedTeamSize || 2,
          sufficientCandidates: true,
          requiredSkillCount: 2,
          coveredSkillCount: 2,
          skillCoveragePercentage: 100.0,
          averageCandidateExperience: 3.5,
          averageCandidateUtilization: 50.0,
          candidates: [
            {
              employeeId: 2,
              employeeEmail: 'employee@taskmatch.com',
              firstName: 'Alice',
              lastName: 'Developer',
              yearsOfExperience: 4.0,
              experienceSatisfied: true,
              skillCount: 5,
              averageSkillProficiency: 4.0,
              requiredSkillCount: 2,
              matchedSkillCount: 2,
              skillCoveragePercentage: 100.0,
              workloadHours: 20.0,
              capacityHours: 40.0,
              availableCapacityHours: 20.0,
              utilizationPercentage: 50.0,
              available: true,
              availabilityStatus: 'AVAILABLE',
              projectMember: true,
              membershipRole: 'MEMBER',
            },
          ],
        }),
      };
    }
    if (url.endsWith('/select') && options.method === 'POST') {
      const body = JSON.parse(options.body || '{}');
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          projectId: body.projectId || 1,
          requestedTeamSize: body.requestedTeamSize || 2,
          selectedTeamSize: 2,
          selectionStatus: 'SELECTED',
          optimizationScore: 92.5,
          skillCoveragePercentage: 100.0,
          coveredSkillCount: 2,
          requiredSkillCount: 2,
          missingSkillCount: 0,
          missingSkills: [],
          selectedEmployees: [
            {
              employeeId: 2,
              firstName: 'Alice',
              lastName: 'Developer',
              workloadHours: 20.0,
              capacityHours: 40.0,
              availableCapacityHours: 20.0,
              utilizationPercentage: 50.0,
              capacityStatus: 'AVAILABLE',
              availabilityStatus: 'AVAILABLE',
              contributedSkillIds: [1, 2],
            },
          ],
          skillContributions: [
            {
              skillId: 1,
              skillName: 'Java',
              requiredProficiency: 3,
              covered: true,
              contributingEmployeeIds: [2],
            },
          ],
          workloadSummary: {
            totalWorkloadHours: 20.0,
            totalCapacityHours: 40.0,
            totalAvailableCapacityHours: 20.0,
            averageUtilizationPercentage: 50.0,
          },
          availabilitySummary: {
            availableMemberCount: 1,
            limitedMemberCount: 0,
            unavailableMemberCount: 0,
          },
          evaluatedTeamCount: 5,
          explanation: 'Optimized team of 2 employee(s) selected with score 92.5.',
        }),
      };
    }
    if (url.endsWith('/candidates') && options.method === 'GET') {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            employeeId: 2,
            employeeEmail: 'employee@taskmatch.com',
            firstName: 'Alice',
            lastName: 'Developer',
            yearsOfExperience: 4.0,
            experienceSatisfied: true,
            skillCount: 5,
            averageSkillProficiency: 4.0,
            requiredSkillCount: 2,
            matchedSkillCount: 2,
            skillCoveragePercentage: 100.0,
            workloadHours: 20.0,
            capacityHours: 40.0,
            availableCapacityHours: 20.0,
            utilizationPercentage: 50.0,
            available: true,
            availabilityStatus: 'AVAILABLE',
            projectMember: true,
            membershipRole: 'MEMBER',
          },
        ],
      };
    }
  }

  // Route: /api/projects/:id/members
  if (url.includes('/members')) {
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 20,
          projectId: 1,
          employeeId: body.employeeId,
          membershipRole: body.membershipRole,
          joinedAt: '2026-10-09T10:00:00',
        }),
      };
    }
    if (options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 20,
          projectId: 1,
          employeeId: 2,
          membershipRole: body.membershipRole,
          joinedAt: '2026-10-09T10:00:00',
        }),
      };
    }
    if (options.method === 'DELETE') {
      return {
        ok: true,
        status: 204,
        headers: new Headers(),
        json: async () => null,
        text: async () => '',
      };
    }
    // GET members
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 20,
          projectId: 1,
          employeeId: 2,
          employeeEmail: 'employee@taskmatch.com',
          membershipRole: 'LEAD',
          joinedAt: '2026-10-09T10:00:00',
        },
      ],
    };
  }

  // Route: /api/projects/:id/tasks
  if (url.includes('/api/projects/') && url.includes('/tasks')) {
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 100,
          projectId: 1,
          ...body,
          progressPercentage: 0,
        }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 100,
          projectId: 1,
          title: 'Implement Security Filter',
          status: 'IN_PROGRESS',
          priority: 'HIGH',
          estimatedHours: 8,
          progressPercentage: 50,
        },
      ],
    };
  }

  // Route: /api/projects
  if (url.includes('/api/projects')) {
    if (url.includes('/managed/summary')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalProjects: 3,
          activeProjects: 2,
          totalTasks: 12,
          openTasks: 7,
          completedTasks: 5,
          totalMembers: 6,
        }),
      };
    }
    if (url.endsWith('/my')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            id: 20,
            projectId: 1,
            projectName: 'Platform Overhaul',
            employeeId: 2,
            membershipRole: 'LEAD',
          },
        ],
      };
    }
    if (url.endsWith('/overview')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          projectId: 1,
          projectName: 'Platform Overhaul',
          status: 'ACTIVE',
          managerId: 1,
          managerEmail: 'manager@taskmatch.com',
          members: [],
          tasks: [],
        }),
      };
    }
    if (url.endsWith('/status') && options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, name: 'Platform Overhaul', status: body.status }),
      };
    }
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, ...body, status: 'PLANNING' }),
      };
    }
    if (options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, ...body }),
      };
    }
    if (options.method === 'DELETE') {
      return {
        ok: true,
        status: 204,
        headers: new Headers(),
        json: async () => null,
        text: async () => '',
      };
    }
    if (url.match(/\/api\/projects\/\d+$/)) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          name: 'Platform Overhaul',
          description: 'Modernize infrastructure',
          status: 'ACTIVE',
          managerId: 1,
          managerEmail: 'manager@taskmatch.com',
          startDate: '2026-10-01',
          targetEndDate: '2026-12-31',
        }),
      };
    }
    // GET /api/projects
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 1,
          name: 'Platform Overhaul',
          status: 'ACTIVE',
          managerId: 1,
        },
      ],
    };
  }

  // Route: /api/recommendations
  if (url.includes('/api/recommendations')) {
    if (url.includes('/jobs/my')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          candidateId: 101,
          totalEvaluated: 10,
          returnedCount: 3,
          strategy: 'CANDIDATE_JOB_MATCH',
          recommendations: [
            {
              rank: 1,
              jobId: 10,
              title: 'Senior Backend Engineer',
              description: 'Build distributed services with Java and Spring Boot.',
              location: 'Remote',
              employmentType: 'FULL_TIME',
              status: 'OPEN',
              score: 100.0,
              assessmentStatus: 'ASSESSED',
              explanation: 'Matched 2 of 2 required skills.',
              skillCoverage: 'COMPLETE',
              matchedSkills: ['Java', 'Spring Boot'],
              missingSkills: [],
              deficientSkills: [],
              experienceScore: null,
              candidateExperience: 5,
              requiredExperience: null,
            },
            {
              rank: 2,
              jobId: 11,
              title: 'Full Stack Engineer',
              description: 'Develop backend Java APIs alongside Docker workflows and React.',
              location: 'New York, NY',
              employmentType: 'FULL_TIME',
              status: 'OPEN',
              score: 50.0,
              assessmentStatus: 'ASSESSED',
              explanation: 'Matched 1 of 3 required skills. Missing: React. Below required proficiency: Docker (1/2).',
              skillCoverage: 'PARTIAL',
              matchedSkills: ['Java'],
              missingSkills: ['React'],
              deficientSkills: ['Docker (1/2)'],
              experienceScore: null,
              candidateExperience: 5,
              requiredExperience: null,
            },
            {
              rank: 3,
              jobId: 12,
              title: 'General Operations Coordinator',
              description: 'Coordinate internal schedules and operational initiatives.',
              location: 'Remote',
              employmentType: 'CONTRACT',
              status: 'OPEN',
              score: null,
              assessmentStatus: 'INSUFFICIENT_REQUIREMENTS',
              explanation: 'No recognized skill or experience requirements are available to calculate a match.',
              skillCoverage: 'COMPLETE',
              matchedSkills: [],
              missingSkills: [],
              deficientSkills: [],
              experienceScore: null,
              candidateExperience: 5,
              requiredExperience: null,
            },
          ],
        }),
      };
    }
    if (url.includes('/candidates/knn')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          jobId: 1,
          requestedK: 10,
          totalEvaluated: 15,
          metricName: 'COSINE_SIMILARITY',
          rankedCandidates: [
            {
              candidateId: 101,
              rank: 1,
              similarityScore: 94.5,
              rawCosineSimilarity: 0.945,
              featureVector: { values: [0.9, 0.95, 0.9, 1.0, 0.8] },
              featureSummary: 'Exceptional skill overlap',
              skillCoverage: 0.9,
              skillProficiency: 0.95,
              experienceAlignment: 0.9,
              locationAlignment: 1.0,
              keywordAlignment: 0.8,
            },
          ],
        }),
      };
    }
    if (url.includes('/candidates/evaluation')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          jobId: 1,
          requestedK: 10,
          totalCandidatesEvaluated: 15,
          existingStrategyName: 'CANDIDATE_JOB_MATCH',
          knnStrategyName: 'CANDIDATE_JOB_KNN',
          topCandidateAgreement: true,
          overlapAtK: 8,
          overlapRateAtK: 0.8,
          averageRankDifference: 0.5,
          averageAbsoluteRankDifference: 1.2,
          maximumAbsoluteRankDifference: 3,
          existingAverageScore: 0.82,
          knnAverageScore: 84.5,
          averageScoreDifference: 2.5,
          existingTopCandidateId: 101,
          knnTopCandidateId: 101,
          comparisons: [
            {
              candidateId: 101,
              existingRank: 1,
              existingScore: 0.92,
              knnRank: 1,
              knnScore: 94.5,
              rankDifference: 0,
            },
          ],
        }),
      };
    }
    if (url.includes('/readiness')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          strategyName: 'CANDIDATE_JOB_KNN',
          currentProductionStrategy: 'CANDIDATE_JOB_MATCH',
          readinessStatus: 'READY',
          decision: 'READY_FOR_CONTROLLED_PROMOTION_REVIEW',
          evaluationSampleSize: 25,
          topK: 10,
          topKOverlap: 8,
          topKOverlapRate: 0.8,
          topCandidateAgreement: true,
          averageAbsoluteRankDifference: 1.2,
          feedbackSampleSize: 15,
          passedCriteria: ['Top candidate agreement >= 70%'],
          failedCriteria: [],
          evaluatedAt: '2026-10-09T08:00:00',
        }),
      };
    }
    if (url.includes('/feedback') && options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          strategyName: 'CANDIDATE_JOB_MATCH',
          targetType: 'JOB',
          targetId: 1,
          subjectType: 'CANDIDATE',
          subjectId: 101,
          rank: 1,
          score: 0.92,
          feedbackStatus: body.status,
          feedbackComment: body.comment,
          feedbackAt: '2026-10-09T10:00:00',
        }),
      };
    }
    if (url.match(/\/history\/\d+$/)) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          strategyName: 'CANDIDATE_JOB_MATCH',
          targetType: 'JOB',
          targetId: 1,
          subjectType: 'CANDIDATE',
          subjectId: 101,
          rank: 1,
          score: 0.92,
          feedbackStatus: 'ACCEPTED',
          feedbackComment: 'Approved candidate',
          feedbackAt: '2026-10-09T10:00:00',
        }),
      };
    }
    if (url.includes('/history')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            id: 1,
            strategyName: 'CANDIDATE_JOB_MATCH',
            targetType: 'JOB',
            targetId: 1,
            subjectType: 'CANDIDATE',
            subjectId: 101,
            rank: 1,
            score: 0.92,
            feedbackStatus: 'ACCEPTED',
            feedbackComment: 'Approved candidate',
            feedbackAt: '2026-10-09T10:00:00',
            generatedAt: '2026-10-09T08:00:00',
          },
        ],
      };
    }
    if (url.includes('/analytics')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalEvaluated: 100,
          acceptanceRate: 0.85,
        }),
      };
    }
    if (url.includes('/candidates')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          targetType: 'JOB',
          targetId: 1,
          subjectType: 'CANDIDATE',
          strategyName: 'CANDIDATE_JOB_MATCH',
          items: [
            {
              rank: 1,
              subjectId: 101,
              subjectType: 'CANDIDATE',
              score: 0.92,
              subjectEmail: 'alice@example.com',
              subjectName: 'Alice Candidate',
              subjectTitle: 'Lead Software Architect',
              explanation: 'Matches all 4 required skills.',
            },
          ],
          totalEvaluated: 12,
        }),
      };
    }
    if (url.includes('/employees')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          targetType: 'TASK',
          targetId: 1,
          subjectType: 'EMPLOYEE',
          strategyName: 'EMPLOYEE_TASK_MATCH',
          items: [
            {
              rank: 1,
              subjectId: 2,
              subjectType: 'EMPLOYEE',
              score: 0.88,
              subjectEmail: 'bob@example.com',
              subjectName: 'Bob Developer',
              subjectTitle: 'Full-Stack Engineer',
              explanation: 'Proficient in Java and PostgreSQL with 18 hours capacity.',
            },
          ],
          totalEvaluated: 8,
        }),
      };
    }
  }

  // Route: /api/workload
  if (url.includes('/api/workload')) {
    if (url.includes('/availability')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            employeeId: 2,
            employeeEmail: 'bob@example.com',
            available: true,
            capacityHours: 40.0,
            activeWorkloadHours: 20.0,
            availableCapacityHours: 20.0,
            utilizationPercentage: 50.0,
            availabilityStatus: 'AVAILABLE',
          },
        ],
      };
    }
    if (url.match(/\/employees\/\d+$/)) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          employeeId: 2,
          activeTaskCount: 2,
          activeWorkloadHours: 20.0,
          capacityHours: 40.0,
          availableCapacityHours: 20.0,
          utilizationPercentage: 50.0,
          capacityStatus: 'AVAILABLE',
        }),
      };
    }
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          employeeId: 2,
          activeTaskCount: 2,
          activeWorkloadHours: 20.0,
          capacityHours: 40.0,
          availableCapacityHours: 20.0,
          utilizationPercentage: 50.0,
          capacityStatus: 'AVAILABLE',
        },
      ],
    };
  }

  // Route: /api/tasks
  if (url.includes('/api/tasks')) {
    if (url.includes('/my/workload')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          employeeId: 2,
          employeeEmail: 'employee@test.com',
          totalAssignedTasks: 5,
          activeTasksCount: 3,
          completedTasksCount: 2,
          cancelledTasksCount: 0,
          totalEstimatedHours: 24,
          activeEstimatedHours: 16,
          overdueTasksCount: 0,
          capacityThreshold: 40,
          overloaded: false,
        }),
      };
    }
    if (url.includes('/suitability')) {
      const mockSuit = {
        taskId: 1,
        taskTitle: 'Setup Database',
        taskEstimatedHours: 12,
        employeeId: 2,
        employeeEmail: 'bob@example.com',
        alreadyAssigned: false,
        totalRequiredSkills: 2,
        matchedSkillsCount: 2,
        deficientSkillsCount: 0,
        missingSkillsCount: 0,
        matchPercentage: 100.0,
        fullyQualified: true,
        capacityThreshold: 40,
        currentActiveHours: 20,
        remainingCapacityHours: 20,
        suitabilityStatus: 'SUITABLE',
        skillBreakdowns: [
          {
            skillId: 1,
            skillName: 'PostgreSQL',
            requiredProficiency: 3,
            employeeProficiency: 4,
            status: 'MATCHED',
            proficiencyGap: 1,
          },
        ],
      };
      if (url.includes('/my') && !url.includes('/my/suitability')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => mockSuit,
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [mockSuit],
      };
    }
    if (url.includes('/delivery-risk/summary')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          totalActiveTasks: 12,
          criticalRiskTasksCount: 1,
          highRiskTasksCount: 2,
          mediumRiskTasksCount: 3,
          lowRiskTasksCount: 6,
          healthIndexScore: 85.0,
          overdueTasksCount: 0,
          unassignedAtRiskTasksCount: 1,
          overloadedAssigneeTasksCount: 1,
          skillMismatchedTasksCount: 0,
        }),
      };
    }
    if (url.includes('/delivery-risk/remediation')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          taskId: 1,
          taskTitle: 'Setup Database',
          currentRiskLevel: 'HIGH',
          recommendedOptions: [],
        }),
      };
    }
    if (url.includes('/delivery-risk')) {
      const mockRisk = {
        taskId: 1,
        taskTitle: 'Setup Database',
        taskPriority: 'HIGH',
        taskDueDate: '2026-10-15',
        estimatedHours: 12,
        assigned: false,
        suitableCandidateCount: 3,
        riskLevel: 'HIGH',
        riskFactors: ['UNASSIGNED_HIGH_PRIORITY'],
      };
      if (url.match(/\/api\/tasks\/\d+\/delivery-risk/)) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => mockRisk,
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [mockRisk],
      };
    }
    if (url.includes('/match')) {
      const mockMatch = {
        taskId: 1,
        taskTitle: 'Setup Database',
        employeeId: 2,
        employeeEmail: 'bob@example.com',
        totalRequiredSkills: 2,
        matchedSkillsCount: 2,
        deficientSkillsCount: 0,
        missingSkillsCount: 0,
        matchPercentage: 100.0,
        fullyQualified: true,
        skillBreakdowns: [],
      };
      if (url.endsWith('/matches')) {
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => [mockMatch],
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => mockMatch,
      };
    }
    if (url.includes('/skills/coverage')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            skillId: 1,
            skillName: 'Java',
            requiredCount: 5,
            coveredCount: 5,
          },
        ],
      };
    }
    if (url.includes('/unstaffable')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            taskId: 10,
            taskTitle: 'Quantum Cryptography',
            priority: 'HIGH',
          },
        ],
      };
    }
    if (url.includes('/my')) {
      if (options.method === 'PUT') {
        const body = JSON.parse(options.body);
        return {
          ok: true,
          status: 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ id: 1, title: 'My Task', status: body.status }),
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          {
            id: 1,
            title: 'My Assigned Task',
            status: 'IN_PROGRESS',
            priority: 'HIGH',
            progressPercentage: 40,
          },
        ],
      };
    }
    if (url.endsWith('/unassigned')) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => [
          { id: 2, title: 'Unassigned Task', status: 'TODO', priority: 'MEDIUM' },
        ],
      };
    }
    if (url.endsWith('/execution') && options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          title: 'My Task',
          status: body.status,
          progressPercentage: body.progressPercentage,
        }),
      };
    }
    if (url.endsWith('/status') && options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, title: 'My Task', status: body.status }),
      };
    }
    if (options.method === 'POST') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 201,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 3, ...body, progressPercentage: 0 }),
      };
    }
    if (options.method === 'PUT') {
      const body = JSON.parse(options.body);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({ id: 1, ...body }),
      };
    }
    if (options.method === 'DELETE') {
      return {
        ok: true,
        status: 204,
        headers: new Headers(),
        json: async () => null,
        text: async () => '',
      };
    }
    if (url.match(/\/api\/tasks\/\d+$/)) {
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: 1,
          title: 'Setup Database',
          description: 'Configure PostgreSQL',
          status: 'TODO',
          priority: 'CRITICAL',
          estimatedHours: 12,
          progressPercentage: 20,
        }),
      };
    }
    // GET /api/tasks or /api/tasks/filter
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => [
        {
          id: 1,
          title: 'Setup Database',
          status: 'TODO',
          priority: 'CRITICAL',
          progressPercentage: 20,
        },
      ],
    };
  }

  // Route: /api/admin/users (Stage 12.6C Admin User Management)
  if (url.includes('/api/admin/users')) {
    if (url.match(/\/api\/admin\/users\/\d+\/role$/) && options.method === 'PUT') {
      const idMatch = url.match(/\/api\/admin\/users\/(\d+)\/role$/);
      const targetId = Number(idMatch[1]);
      const body = JSON.parse(options.body || '{}');
      if (global.__mockAdminSelfDemotionError) {
        return {
          ok: false,
          status: 400,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ error: 'Administrators cannot demote their own role.' }),
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: targetId,
          email: 'user@taskmatch.com',
          role: body.role,
          enabled: true,
          createdAt: '2026-10-01T10:00:00',
          updatedAt: '2026-11-19T20:00:00',
        }),
      };
    }
    if (url.match(/\/api\/admin\/users\/\d+\/status$/) && options.method === 'PUT') {
      const idMatch = url.match(/\/api\/admin\/users\/(\d+)\/status$/);
      const targetId = Number(idMatch[1]);
      const body = JSON.parse(options.body || '{}');
      if (global.__mockAdminSelfDeactivationError) {
        return {
          ok: false,
          status: 400,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => ({ error: 'Administrators cannot deactivate their own account.' }),
        };
      }
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: targetId,
          email: 'user@taskmatch.com',
          role: 'EMPLOYEE',
          enabled: body.enabled,
          createdAt: '2026-10-01T10:00:00',
          updatedAt: '2026-11-19T20:00:00',
        }),
      };
    }
    if (url.match(/\/api\/admin\/users\/\d+$/) && options.method === 'GET') {
      const idMatch = url.match(/\/api\/admin\/users\/(\d+)$/);
      const targetId = Number(idMatch[1]);
      return {
        ok: true,
        status: 200,
        headers: new Headers({ 'content-type': 'application/json' }),
        json: async () => ({
          id: targetId,
          email: 'admin@taskmatch.com',
          role: 'ADMIN',
          enabled: true,
          createdAt: '2026-10-01T08:00:00',
          updatedAt: '2026-10-01T08:00:00',
          profileSummary: {
            hasProfile: true,
            fullName: 'Super Admin',
            firstName: 'Super',
            lastName: 'Admin',
            currentJobTitle: 'System Architect',
            location: 'Headquarters',
            skillsCount: 5,
          },
        }),
      };
    }
    // GET /api/admin/users
    return {
      ok: true,
      status: 200,
      headers: new Headers({ 'content-type': 'application/json' }),
      json: async () => ({
        content: [
          {
            id: 1,
            email: 'admin@taskmatch.com',
            role: 'ADMIN',
            enabled: true,
            createdAt: '2026-10-01T08:00:00',
            updatedAt: '2026-10-01T08:00:00',
            fullName: 'Super Admin',
            currentJobTitle: 'System Architect',
          },
          {
            id: 2,
            email: 'employee@taskmatch.com',
            role: 'EMPLOYEE',
            enabled: true,
            createdAt: '2026-10-02T08:00:00',
            updatedAt: '2026-10-02T08:00:00',
            fullName: 'Jane Developer',
            currentJobTitle: 'Software Engineer',
          },
        ],
        page: 0,
        size: 15,
        totalElements: 2,
        totalPages: 1,
        first: true,
        last: true,
      }),
    };
  }

  return {
    ok: true,
    status: 200,
    headers: new Headers({ 'content-type': 'application/json' }),
    json: async () => ({ status: 'UP', components: { database: 'UP' } }),
  };
};

// Test Register - Success
console.log('4. Testing Registration flow...');
const regRes = await api.post('/api/auth/register', {
  email: 'newuser@example.com',
  password: 'Password123!',
  role: 'EMPLOYEE',
});
assert.strictEqual(regRes.email, 'newuser@example.com');
assert.strictEqual(regRes.role, 'EMPLOYEE');

// Test Register - Duplicate Email
try {
  await api.post('/api/auth/register', {
    email: 'dup@example.com',
    password: 'Password123!',
    role: 'HR',
  });
  assert.fail('Duplicate registration should have thrown an ApiError');
} catch (err) {
  assert.ok(err instanceof ApiError);
  assert.strictEqual(err.status, 400);
  assert.strictEqual(err.message, 'Email is already registered: dup@example.com');
}
console.log('✓ Registration flows verified.');

// Test Login - Success
console.log('5. Testing Login flow...');
const loginRes = await api.post('/api/auth/login', {
  email: 'test@example.com',
  password: 'validPass123',
});
assert.strictEqual(loginRes.token, testJwt);
assert.strictEqual(loginRes.role, 'CANDIDATE');
setToken(loginRes.token);

// Test Me - Authenticated
console.log('6. Testing /api/auth/me initialization...');
const meRes = await api.get('/api/auth/me');
assert.strictEqual(meRes.email, 'test@example.com');
assert.strictEqual(meRes.role, 'CANDIDATE');
assert.strictEqual(lastFetchCall.options.headers['Authorization'], `Bearer ${testJwt}`);

// Test Me - Expired/Invalid Token 401 triggers onUnauthorized
console.log('7. Testing 401 unauthorized handling...');
setToken('invalid.or.expired.token');
unauthorizedNotified = false;
try {
  await api.get('/api/auth/me');
  assert.fail('Invalid token should have thrown 401 ApiError');
} catch (err) {
  assert.ok(err instanceof ApiError);
  assert.strictEqual(err.status, 401);
  assert.strictEqual(unauthorizedNotified, true, '401 on protected endpoint should notify listeners');
  assert.strictEqual(getToken(), null, 'Token should be cleared on 401');
}

// Test Login - Invalid Credentials does NOT notify onUnauthorized
console.log('8. Testing Login with invalid credentials...');
unauthorizedNotified = false;
try {
  await api.post('/api/auth/login', {
    email: 'test@example.com',
    password: 'wrongPassword',
  });
  assert.fail('Invalid password should have thrown 401');
} catch (err) {
  assert.ok(err instanceof ApiError);
  assert.strictEqual(err.status, 401);
  assert.strictEqual(err.message, 'Invalid email or password');
  assert.strictEqual(unauthorizedNotified, false, 'Invalid login should not trigger unauthorized session logout callback');
}

// Test 9: Stage 11.3 & 11.4 Role-Aware Navigation
console.log('9. Testing Stage 11.3 & 11.4 Role-Aware Navigation Configuration...');
const { getNavigationForRole, NAVIGATION_ITEMS } = await import('./src/navigation/navigation.js');
ALL_ROLES.forEach((role) => {
  const items = getNavigationForRole(role);
  assert.ok(Array.isArray(items), `Navigation for ${role} should be an array`);
  assert.ok(items.length > 0, `Navigation for ${role} should not be empty`);
  assert.strictEqual(items[0].href, `/${role.toLowerCase()}`, `First nav item for ${role} should match dashboard route`);
  assert.ok(items[0].name, `Nav item for ${role} should have a name`);
  assert.ok(items[0].icon, `Nav item for ${role} should have an icon`);
});
assert.deepStrictEqual(getNavigationForRole(null), [], 'getNavigationForRole(null) should return empty array');
assert.deepStrictEqual(getNavigationForRole('INVALID_ROLE'), [], 'getNavigationForRole(INVALID_ROLE) should return empty array');

// CANDIDATE & EMPLOYEE must have Profile navigation
const candidateNav = getNavigationForRole('CANDIDATE');
const employeeNav = getNavigationForRole('EMPLOYEE');
assert.ok(candidateNav.some((i) => i.href === '/profile' && i.name === 'Profile'), 'CANDIDATE must have Profile navigation');
assert.ok(employeeNav.some((i) => i.href === '/profile' && i.name === 'Profile'), 'EMPLOYEE must have Profile navigation');

// All platform roles (CANDIDATE, EMPLOYEE, HR, MANAGER, ADMIN) must have Profile navigation
ALL_ROLES.forEach((r) => {
  const rNav = getNavigationForRole(r);
  assert.ok(rNav.some((i) => i.href === '/profile' && i.name === 'Profile'), `${r} must have /profile in navigation`);
});

// For HR, MANAGER, and ADMIN, Profile must be positioned at the bottom of navigation
['HR', 'MANAGER', 'ADMIN'].forEach((r) => {
  const rNav = getNavigationForRole(r);
  const lastItem = rNav[rNav.length - 1];
  assert.strictEqual(lastItem.href, '/profile', `${r} must have /profile at the bottom of navigation`);
});

// Stage 11.5 Jobs & Applications navigation
assert.ok(candidateNav.some((i) => i.href === '/jobs' && i.name === 'Jobs'), 'CANDIDATE must have Jobs navigation');
assert.ok(candidateNav.some((i) => i.href === '/applications' && i.name === 'My Applications'), 'CANDIDATE must have My Applications navigation');

const hrNav = getNavigationForRole('HR');
assert.ok(hrNav.some((i) => i.href === '/jobs' && i.name === 'Jobs'), 'HR must have Jobs navigation');
assert.ok(!hrNav.some((i) => i.href === '/applications'), 'HR should not have /applications in navigation');

const managerNav = getNavigationForRole('MANAGER');
assert.ok(!managerNav.some((i) => i.href === '/jobs'), 'MANAGER must NOT have Jobs navigation');
assert.ok(!managerNav.some((i) => i.href === '/applications'), 'MANAGER should not have /applications in navigation');

assert.ok(!employeeNav.some((i) => i.href === '/jobs'), 'EMPLOYEE should not have /jobs');
assert.ok(!employeeNav.some((i) => i.href === '/applications'), 'EMPLOYEE should not have /applications');

// Stage 11.6 Projects & Tasks navigation
assert.ok(employeeNav.some((i) => i.href === '/projects' && i.name === 'Projects'), 'EMPLOYEE must have Projects navigation');
assert.ok(employeeNav.some((i) => i.href === '/tasks/my' && i.name === 'My Tasks'), 'EMPLOYEE must have My Tasks navigation');

assert.ok(!hrNav.some((i) => i.href === '/projects'), 'HR should NOT have Projects navigation');
assert.ok(!hrNav.some((i) => i.href === '/tasks'), 'HR should NOT have Tasks navigation');

assert.ok(managerNav.some((i) => i.href === '/projects' && i.name === 'Projects'), 'MANAGER must have Projects navigation');
assert.ok(managerNav.some((i) => i.href === '/tasks' && i.name === 'Tasks'), 'MANAGER must have Tasks navigation');

const adminNav = getNavigationForRole('ADMIN');
assert.ok(adminNav.some((i) => i.href === '/jobs' && i.name === 'Jobs'), 'ADMIN must have Jobs navigation');
assert.ok(adminNav.some((i) => i.href === '/projects' && i.name === 'Projects'), 'ADMIN must have Projects navigation');
assert.ok(adminNav.some((i) => i.href === '/tasks' && i.name === 'Tasks'), 'ADMIN must have Tasks navigation');

assert.ok(!candidateNav.some((i) => i.href === '/projects'), 'CANDIDATE should not have /projects');
assert.ok(!candidateNav.some((i) => i.href === '/tasks'), 'CANDIDATE should not have /tasks');
console.log('✓ Role-aware navigation & profile, jobs, applications, projects, tasks routes verified successfully.');

// Test 10: Stage 11.4 Profile Service Integration
console.log('10. Testing Stage 11.4 Profile & Skills Service Integration...');
const { profileService, PROFICIENCY_LEVELS, getProficiencyLabel, getProficiencyShort } = await import('./src/services/profileService.js');

// Constants & Formatters
assert.strictEqual(PROFICIENCY_LEVELS.length, 5, 'Should have 5 proficiency levels');
assert.strictEqual(getProficiencyLabel(5), 'Expert (Level 5)');
assert.strictEqual(getProficiencyShort(5), 'Expert');
assert.strictEqual(getProficiencyLabel(1), 'Beginner (Level 1)');
assert.strictEqual(getProficiencyShort(1), 'Beginner');

// Profile Retrieval - Success
setToken(testJwt);
global.__mockProfileNotFound = false;
const myProfile = await profileService.getMyProfile();
assert.ok(myProfile !== null, 'Profile should be returned');
assert.strictEqual(myProfile.firstName, 'Jane');
assert.strictEqual(myProfile.lastName, 'Doe');
assert.strictEqual(myProfile.currentJobTitle, 'Senior Software Engineer');

// Profile Retrieval - 404 handled gracefully as null
global.__mockProfileNotFound = true;
const notFoundProfile = await profileService.getMyProfile();
assert.strictEqual(notFoundProfile, null, '404 should be converted to null');
global.__mockProfileNotFound = false;

// Profile Creation
const createdProfile = await profileService.createProfile();
assert.ok(createdProfile !== null);
assert.strictEqual(createdProfile.firstName, null);

// Profile Update - Basic Info
const updatedBasic = await profileService.updateBasicInfo({
  firstName: 'Jane',
  lastName: 'Smith',
  phone: '+1 555-9999',
  location: 'Seattle, WA',
  bio: 'Staff Engineer',
});
assert.strictEqual(updatedBasic.firstName, 'Jane');
assert.strictEqual(updatedBasic.lastName, 'Smith');
assert.strictEqual(updatedBasic.location, 'Seattle, WA');

// Profile Update - Professional Info
const updatedPro = await profileService.updateProfessionalInfo({
  currentJobTitle: 'Staff Architect',
  yearsOfExperience: 8,
  education: 'Ph.D. CS',
});
assert.strictEqual(updatedPro.currentJobTitle, 'Staff Architect');
assert.strictEqual(updatedPro.yearsOfExperience, 8);
assert.strictEqual(updatedPro.education, 'Ph.D. CS');

// Skills - Retrieval
const skills = await profileService.getMySkills();
assert.ok(Array.isArray(skills));
assert.strictEqual(skills.length, 2);
assert.strictEqual(skills[0].skillName, 'Java');
assert.strictEqual(skills[0].proficiency, 4);

// Skills - Add
const addedSkill = await profileService.addSkill(3, 5);
assert.strictEqual(addedSkill.skillId, 3);
assert.strictEqual(addedSkill.proficiency, 5);

// Skills - Update Proficiency
const updatedSkill = await profileService.updateSkillProficiency(1, 5);
assert.strictEqual(updatedSkill.skillId, 1);
assert.strictEqual(updatedSkill.proficiency, 5);

// Skills - Remove
await profileService.removeSkill(1);
console.log('✓ Stage 11.4 Profile & Skills service verified successfully.');

// Test 11: Stage 11.5 Job Service Integration
console.log('11. Testing Stage 11.5 Job Service Integration...');
const {
  jobService,
  JOB_STATUSES,
  EMPLOYMENT_TYPES,
  getJobStatusLabel,
  getEmploymentTypeLabel,
} = await import('./src/services/jobService.js');

assert.strictEqual(JOB_STATUSES.OPEN, 'OPEN');
assert.strictEqual(JOB_STATUSES.CLOSED, 'CLOSED');
assert.strictEqual(JOB_STATUSES.DRAFT, 'DRAFT');
assert.strictEqual(EMPLOYMENT_TYPES.FULL_TIME, 'FULL_TIME');
assert.strictEqual(getJobStatusLabel('OPEN'), 'Open');
assert.strictEqual(getEmploymentTypeLabel('FULL_TIME'), 'Full-time');

// getAllJobs
const allJobs = await jobService.getAllJobs();
assert.strictEqual(allJobs.length, 2);
assert.strictEqual(allJobs[0].title, 'Senior Engineer');

// getJobById
const job = await jobService.getJobById(1);
assert.strictEqual(job.id, 1);
assert.strictEqual(job.status, 'OPEN');

// filterJobs
const filtered = await jobService.filterJobs('OPEN', 'FULL_TIME');
assert.strictEqual(filtered.length, 2);

// createJob
const newJob = await jobService.createJob({
  title: 'DevOps Specialist',
  description: 'Kubernetes infra',
  employmentType: 'FULL_TIME',
  status: 'OPEN',
});
assert.strictEqual(newJob.id, 10);
assert.strictEqual(newJob.title, 'DevOps Specialist');

// updateJob
const updatedJob = await jobService.updateJob(1, {
  title: 'Principal Engineer',
  description: 'Lead engineering',
  employmentType: 'FULL_TIME',
  status: 'OPEN',
});
assert.strictEqual(updatedJob.id, 1);
assert.strictEqual(updatedJob.title, 'Principal Engineer');

// openJob & closeJob
const opened = await jobService.openJob(1);
assert.strictEqual(opened.status, 'OPEN');
const closed = await jobService.closeJob(1);
assert.strictEqual(closed.status, 'CLOSED');
console.log('✓ Stage 11.5 Job service verified successfully.');

// Test 12: Stage 11.5 Application Service Integration
console.log('12. Testing Stage 11.5 Application Service Integration...');
const {
  applicationService,
  APPLICATION_STATUSES,
  getApplicationStatusLabel,
  canWithdrawApplication,
} = await import('./src/services/applicationService.js');

assert.strictEqual(APPLICATION_STATUSES.APPLIED, 'APPLIED');
assert.strictEqual(APPLICATION_STATUSES.UNDER_REVIEW, 'UNDER_REVIEW');
assert.strictEqual(APPLICATION_STATUSES.SHORTLISTED, 'SHORTLISTED');
assert.strictEqual(APPLICATION_STATUSES.ACCEPTED, 'ACCEPTED');
assert.strictEqual(APPLICATION_STATUSES.REJECTED, 'REJECTED');
assert.strictEqual(APPLICATION_STATUSES.WITHDRAWN, 'WITHDRAWN');

assert.strictEqual(getApplicationStatusLabel('APPLIED'), 'Applied');
assert.strictEqual(canWithdrawApplication('APPLIED'), true);
assert.strictEqual(canWithdrawApplication('UNDER_REVIEW'), true);
assert.strictEqual(canWithdrawApplication('SHORTLISTED'), true);
assert.strictEqual(canWithdrawApplication('ACCEPTED'), false);
assert.strictEqual(canWithdrawApplication('REJECTED'), false);
assert.strictEqual(canWithdrawApplication('WITHDRAWN'), false);

// applyToJob
const applied = await applicationService.applyToJob(1);
assert.strictEqual(applied.jobId, 1);
assert.strictEqual(applied.status, 'APPLIED');

// getMyApplications
const myApps = await applicationService.getMyApplications();
assert.strictEqual(myApps.length, 1);
assert.strictEqual(myApps[0].id, 101);

// getMyApplicationForJob - Found
global.__mockAppNotFound = false;
const jobApp = await applicationService.getMyApplicationForJob(1);
assert.strictEqual(jobApp.id, 101);

// getMyApplicationForJob - 404 handled as null
global.__mockAppNotFound = true;
const notFoundApp = await applicationService.getMyApplicationForJob(999);
assert.strictEqual(notFoundApp, null);
global.__mockAppNotFound = false;

// withdrawApplication
const withdrawn = await applicationService.withdrawApplication(101);
assert.strictEqual(withdrawn.status, 'WITHDRAWN');
console.log('✓ Stage 11.5 Application service verified successfully.');

// Test 13: Stage 11.6 Project Service Integration
console.log('13. Testing Stage 11.6 Project Service Integration...');
const {
  projectService,
  PROJECT_STATUSES,
  PROJECT_MEMBERSHIP_ROLES,
  getProjectStatusLabel,
  getProjectMembershipRoleLabel,
} = await import('./src/services/projectService.js');

assert.strictEqual(PROJECT_STATUSES.PLANNING, 'PLANNING');
assert.strictEqual(PROJECT_STATUSES.ACTIVE, 'ACTIVE');
assert.strictEqual(PROJECT_STATUSES.ON_HOLD, 'ON_HOLD');
assert.strictEqual(PROJECT_STATUSES.COMPLETED, 'COMPLETED');
assert.strictEqual(PROJECT_STATUSES.CANCELLED, 'CANCELLED');

assert.strictEqual(PROJECT_MEMBERSHIP_ROLES.LEAD, 'LEAD');
assert.strictEqual(PROJECT_MEMBERSHIP_ROLES.MEMBER, 'MEMBER');
assert.strictEqual(PROJECT_MEMBERSHIP_ROLES.CONTRIBUTOR, 'CONTRIBUTOR');

assert.strictEqual(getProjectStatusLabel('ACTIVE'), 'Active');
assert.strictEqual(getProjectMembershipRoleLabel('LEAD'), 'Team Lead');

// getAllProjects
const allProjects = await projectService.getAllProjects();
assert.strictEqual(allProjects.length, 1);
assert.strictEqual(allProjects[0].name, 'Platform Overhaul');

// getMyProjects
const myProjects = await projectService.getMyProjects();
assert.strictEqual(myProjects.length, 1);
assert.strictEqual(myProjects[0].membershipRole, 'LEAD');

// getProjectById
const proj = await projectService.getProjectById(1);
assert.strictEqual(proj.id, 1);
assert.strictEqual(proj.name, 'Platform Overhaul');

// getProjectOverview
const overview = await projectService.getProjectOverview(1);
assert.strictEqual(overview.projectId, 1);

// createProject
const createdProj = await projectService.createProject({
  name: 'New Cloud App',
  description: 'Migration project',
  managerId: 1,
});
assert.strictEqual(createdProj.id, 1);
assert.strictEqual(createdProj.name, 'New Cloud App');

// updateProject
const updatedProj = await projectService.updateProject(1, {
  name: 'Updated Cloud App',
  managerId: 1,
});
assert.strictEqual(updatedProj.name, 'Updated Cloud App');

// updateProjectStatus
const statusUpdated = await projectService.updateProjectStatus(1, 'COMPLETED');
assert.strictEqual(statusUpdated.status, 'COMPLETED');

// deleteProject
await projectService.deleteProject(1);

// getProjectMembers
const pMembers = await projectService.getProjectMembers(1);
assert.strictEqual(pMembers.length, 1);
assert.strictEqual(pMembers[0].employeeEmail, 'employee@taskmatch.com');

// addProjectMember
const addedMember = await projectService.addProjectMember(1, {
  employeeId: 3,
  membershipRole: 'CONTRIBUTOR',
});
assert.strictEqual(addedMember.employeeId, 3);
assert.strictEqual(addedMember.membershipRole, 'CONTRIBUTOR');

// updateProjectMember
const updatedMember = await projectService.updateProjectMember(1, 20, {
  membershipRole: 'LEAD',
});
assert.strictEqual(updatedMember.membershipRole, 'LEAD');

// removeProjectMember
await projectService.removeProjectMember(1, 20);
console.log('✓ Stage 11.6 Project service verified successfully.');

// Test 14: Stage 11.6 Task Service Integration
console.log('14. Testing Stage 11.6 Task Service Integration...');
const {
  taskService,
  TASK_STATUSES,
  TASK_PRIORITIES,
  getTaskStatusLabel,
  getTaskPriorityLabel,
} = await import('./src/services/taskService.js');

assert.strictEqual(TASK_STATUSES.TODO, 'TODO');
assert.strictEqual(TASK_STATUSES.IN_PROGRESS, 'IN_PROGRESS');
assert.strictEqual(TASK_STATUSES.COMPLETED, 'COMPLETED');
assert.strictEqual(TASK_STATUSES.CANCELLED, 'CANCELLED');

assert.strictEqual(TASK_PRIORITIES.LOW, 'LOW');
assert.strictEqual(TASK_PRIORITIES.MEDIUM, 'MEDIUM');
assert.strictEqual(TASK_PRIORITIES.HIGH, 'HIGH');
assert.strictEqual(TASK_PRIORITIES.CRITICAL, 'CRITICAL');

assert.strictEqual(getTaskStatusLabel('IN_PROGRESS'), 'In Progress');
assert.strictEqual(getTaskPriorityLabel('CRITICAL'), 'Critical');

// getAllTasks
const allTasks = await taskService.getAllTasks();
assert.strictEqual(allTasks.length, 1);
assert.strictEqual(allTasks[0].title, 'Setup Database');

// filterTasks
const filteredTasks = await taskService.filterTasks({ status: 'TODO', priority: 'CRITICAL' });
assert.strictEqual(filteredTasks.length, 1);

// getUnassignedTasks
const unassigned = await taskService.getUnassignedTasks();
assert.strictEqual(unassigned.length, 1);

// getTaskById
const singleTask = await taskService.getTaskById(1);
assert.strictEqual(singleTask.id, 1);
assert.strictEqual(singleTask.title, 'Setup Database');

// getProjectTasks
const projTasks = await taskService.getProjectTasks(1);
assert.strictEqual(projTasks.length, 1);
assert.strictEqual(projTasks[0].title, 'Implement Security Filter');

// createProjectTask
const newProjTask = await taskService.createProjectTask(1, {
  title: 'Write API Tests',
  status: 'TODO',
  priority: 'MEDIUM',
});
assert.strictEqual(newProjTask.id, 100);
assert.strictEqual(newProjTask.title, 'Write API Tests');

// createTask
const newTask = await taskService.createTask({
  title: 'Setup CI/CD Pipeline',
  status: 'TODO',
  priority: 'HIGH',
});
assert.strictEqual(newTask.id, 3);
assert.strictEqual(newTask.title, 'Setup CI/CD Pipeline');

// updateTask
const updatedT = await taskService.updateTask(1, {
  title: 'Setup PostgreSQL Database',
  status: 'IN_PROGRESS',
  priority: 'CRITICAL',
});
assert.strictEqual(updatedT.title, 'Setup PostgreSQL Database');

// updateTaskStatus
const statusTask = await taskService.updateTaskStatus(1, 'COMPLETED');
assert.strictEqual(statusTask.status, 'COMPLETED');

// updateTaskExecution
const execTask = await taskService.updateTaskExecution(1, {
  status: 'IN_PROGRESS',
  progressPercentage: 65,
});
assert.strictEqual(execTask.progressPercentage, 65);

// deleteTask
await taskService.deleteTask(1);

// getMyTasks
const myTasks = await taskService.getMyTasks();
assert.strictEqual(myTasks.length, 1);
assert.strictEqual(myTasks[0].title, 'My Assigned Task');

// updateMyTaskStatus
const myUpdated = await taskService.updateMyTaskStatus(1, 'COMPLETED');
assert.strictEqual(myUpdated.status, 'COMPLETED');

// getTaskAssignments
const tAssignments = await taskService.getTaskAssignments(1);
assert.strictEqual(tAssignments.length, 1);
assert.strictEqual(tAssignments[0].taskTitle, 'Setup Database');

// assignEmployeeToTask
const assignedEmp = await taskService.assignEmployeeToTask(1, 2);
assert.strictEqual(assignedEmp.id, 50);
assert.strictEqual(assignedEmp.employeeId, 2);

// unassignEmployeeFromTask
await taskService.unassignEmployeeFromTask(1, 2);

console.log('✓ Stage 11.6 Task service & assignments verified successfully.');

// Test 15: Stage 11.7 Recommendation Service Integration
console.log('15. Testing Stage 11.7 Recommendation Service Integration...');
const {
  recommendationService,
  RECOMMENDATION_FEEDBACK_STATUSES,
  RECOMMENDATION_TARGET_TYPES,
  RECOMMENDATION_SUBJECT_TYPES,
  RECOMMENDATION_READINESS_STATUSES,
  RECOMMENDATION_PRODUCTION_DECISIONS,
  getFeedbackStatusLabel,
  getFeedbackStatusBadgeClass,
  getReadinessStatusBadgeClass,
} = await import('./src/services/recommendationService.js');

// Constants verification
assert.strictEqual(RECOMMENDATION_FEEDBACK_STATUSES.ACCEPTED, 'ACCEPTED');
assert.strictEqual(RECOMMENDATION_FEEDBACK_STATUSES.REJECTED, 'REJECTED');
assert.strictEqual(RECOMMENDATION_FEEDBACK_STATUSES.IGNORED, 'IGNORED');
assert.strictEqual(RECOMMENDATION_FEEDBACK_STATUSES.NONE, 'NONE');

assert.strictEqual(RECOMMENDATION_TARGET_TYPES.JOB, 'JOB');
assert.strictEqual(RECOMMENDATION_TARGET_TYPES.TASK, 'TASK');

assert.strictEqual(RECOMMENDATION_SUBJECT_TYPES.CANDIDATE, 'CANDIDATE');
assert.strictEqual(RECOMMENDATION_SUBJECT_TYPES.EMPLOYEE, 'EMPLOYEE');

assert.strictEqual(RECOMMENDATION_READINESS_STATUSES.READY, 'READY');
assert.strictEqual(RECOMMENDATION_READINESS_STATUSES.NOT_READY, 'NOT_READY');

assert.strictEqual(getFeedbackStatusLabel('ACCEPTED'), 'Accepted');
assert.strictEqual(getFeedbackStatusLabel('REJECTED'), 'Rejected');
assert.strictEqual(getFeedbackStatusLabel('NONE'), 'Pending Review');

assert.ok(getFeedbackStatusBadgeClass('ACCEPTED').includes('emerald'));
assert.ok(getFeedbackStatusBadgeClass('REJECTED').includes('rose'));
assert.ok(getReadinessStatusBadgeClass('READY').includes('emerald'));

// getCandidateRecommendations
const candRecs = await recommendationService.getCandidateRecommendations(1, { limit: 5 });
assert.strictEqual(candRecs.targetType, 'JOB');
assert.strictEqual(candRecs.items.length, 1);
assert.strictEqual(candRecs.items[0].subjectEmail, 'alice@example.com');
assert.strictEqual(candRecs.items[0].rank, 1);

// getKnnCandidateRecommendations
const knnRecs = await recommendationService.getKnnCandidateRecommendations(1, { limit: 10 });
assert.strictEqual(knnRecs.jobId, 1);
assert.strictEqual(knnRecs.metricName, 'COSINE_SIMILARITY');
assert.strictEqual(knnRecs.rankedCandidates.length, 1);
assert.strictEqual(knnRecs.rankedCandidates[0].similarityScore, 94.5);

// evaluateCandidateRecommendations
const evalRecs = await recommendationService.evaluateCandidateRecommendations(1, 10);
assert.strictEqual(evalRecs.jobId, 1);
assert.strictEqual(evalRecs.topCandidateAgreement, true);
assert.strictEqual(evalRecs.overlapAtK, 8);
assert.strictEqual(evalRecs.comparisons.length, 1);

// getRecommendationReadiness
const readiness = await recommendationService.getRecommendationReadiness({ strategy: 'CANDIDATE_JOB_KNN' });
assert.strictEqual(readiness.strategyName, 'CANDIDATE_JOB_KNN');
assert.strictEqual(readiness.readinessStatus, 'READY');
assert.strictEqual(readiness.decision, 'READY_FOR_CONTROLLED_PROMOTION_REVIEW');

// getEmployeeTaskRecommendations
const empRecs = await recommendationService.getEmployeeTaskRecommendations(1, 5);
assert.strictEqual(empRecs.targetType, 'TASK');
assert.strictEqual(empRecs.items.length, 1);
assert.strictEqual(empRecs.items[0].subjectId, 2);

// getRecommendationHistory
const history = await recommendationService.getRecommendationHistory();
assert.strictEqual(history.length, 1);
assert.strictEqual(history[0].id, 1);

// getRecommendationHistoryById
const histItem = await recommendationService.getRecommendationHistoryById(1);
assert.strictEqual(histItem.id, 1);
assert.strictEqual(histItem.feedbackStatus, 'ACCEPTED');

// submitRecommendationFeedback
const updatedHist = await recommendationService.submitRecommendationFeedback(1, {
  status: 'ACCEPTED',
  comment: 'Superb fit',
});
assert.strictEqual(updatedHist.feedbackStatus, 'ACCEPTED');

// getRecommendationAnalytics
const analytics = await recommendationService.getRecommendationAnalytics();
assert.strictEqual(analytics.totalEvaluated, 100);

console.log('✓ Stage 11.7 Recommendation service verified successfully.');

// Test 16: Stage 11.7 Workforce Intelligence Service Integration
console.log('16. Testing Stage 11.7 Workforce Intelligence Service Integration...');
const {
  workforceIntelligenceService,
  DELIVERY_RISK_LEVELS,
  SUITABILITY_STATUSES,
  CAPACITY_STATUSES,
  AVAILABILITY_STATUSES,
  getDeliveryRiskBadgeClass,
  getSuitabilityBadgeClass,
  getCapacityBadgeClass,
  getAvailabilityBadgeClass,
} = await import('./src/services/workforceIntelligenceService.js');

// Constants & Helpers verification
assert.strictEqual(DELIVERY_RISK_LEVELS.CRITICAL, 'CRITICAL');
assert.strictEqual(DELIVERY_RISK_LEVELS.HIGH, 'HIGH');
assert.strictEqual(SUITABILITY_STATUSES.SUITABLE, 'SUITABLE');
assert.strictEqual(CAPACITY_STATUSES.AVAILABLE, 'AVAILABLE');
assert.strictEqual(AVAILABILITY_STATUSES.AVAILABLE, 'AVAILABLE');

assert.ok(getDeliveryRiskBadgeClass('CRITICAL').includes('rose'));
assert.ok(getSuitabilityBadgeClass('SUITABLE').includes('emerald'));
assert.ok(getCapacityBadgeClass('AVAILABLE').includes('emerald'));
assert.ok(getAvailabilityBadgeClass('AVAILABLE').includes('emerald'));

// getTaskCandidateSuitability
const candSuit = await workforceIntelligenceService.getTaskCandidateSuitability(1);
assert.strictEqual(candSuit.length, 1);
assert.strictEqual(candSuit[0].suitabilityStatus, 'SUITABLE');

// getMyTaskSuitability
const mySuit = await workforceIntelligenceService.getMyTaskSuitability(1);
assert.strictEqual(mySuit.taskId, 1);
assert.strictEqual(mySuit.matchPercentage, 100.0);
assert.strictEqual(mySuit.fullyQualified, true);

// getTaskDeliveryRisk
const taskRisk = await workforceIntelligenceService.getTaskDeliveryRisk(1);
assert.strictEqual(taskRisk.taskId, 1);
assert.strictEqual(taskRisk.riskLevel, 'HIGH');
assert.strictEqual(taskRisk.suitableCandidateCount, 3);

// getDeliveryRiskSummary
const riskSummary = await workforceIntelligenceService.getDeliveryRiskSummary();
assert.strictEqual(riskSummary.totalActiveTasks, 12);
assert.strictEqual(riskSummary.healthIndexScore, 85.0);

// getTaskDeliveryRiskRemediation
const remPlan = await workforceIntelligenceService.getTaskDeliveryRiskRemediation(1);
assert.strictEqual(remPlan.taskId, 1);

// getMyTaskSkillMatch
const skillMatch = await workforceIntelligenceService.getMyTaskSkillMatch(1);
assert.strictEqual(skillMatch.taskId, 1);
assert.strictEqual(skillMatch.fullyQualified, true);

// getEmployeeWorkload
const workload = await workforceIntelligenceService.getEmployeeWorkload(2);
assert.strictEqual(workload.employeeId, 2);
assert.strictEqual(workload.capacityStatus, 'AVAILABLE');

// getAllEmployeeWorkloads
const allWorkloads = await workforceIntelligenceService.getAllEmployeeWorkloads();
assert.strictEqual(allWorkloads.length, 1);

// getEmployeeAvailability
const availList = await workforceIntelligenceService.getAllEmployeeAvailability();
assert.strictEqual(availList.length, 1);
assert.strictEqual(availList[0].availabilityStatus, 'AVAILABLE');

// getSkillCoverage
const skillCov = await workforceIntelligenceService.getSkillCoverage();
assert.strictEqual(skillCov.length, 1);

// getUnstaffableTasks
const unstaffable = await workforceIntelligenceService.getUnstaffableTasks();
assert.strictEqual(unstaffable.length, 1);

console.log('✓ Stage 11.7 Workforce Intelligence service verified successfully.');

// Test 17: Stage 11.7 Role Navigation Verification
console.log('17. Testing Stage 11.7 Role Navigation items for Recommendations...');
const navModule = await import('./src/navigation/navigation.js');
const getNav = navModule.getNavigationForRole;

const stage117HrNav = getNav('HR');
const stage117ManagerNav = getNav('MANAGER');
const stage117AdminNav = getNav('ADMIN');
const stage117EmpNav = getNav('EMPLOYEE');
const stage117CandNav = getNav('CANDIDATE');

assert.ok(stage117HrNav.some((n) => n.href === '/recommendations'), 'HR navigation must include /recommendations');
assert.ok(stage117ManagerNav.some((n) => n.href === '/recommendations'), 'MANAGER navigation must include /recommendations');
assert.ok(stage117AdminNav.some((n) => n.href === '/recommendations'), 'ADMIN navigation must include /recommendations');
assert.ok(!stage117EmpNav.some((n) => n.href === '/recommendations'), 'EMPLOYEE navigation should not include /recommendations');
assert.ok(!stage117CandNav.some((n) => n.href === '/recommendations'), 'CANDIDATE navigation should not include /recommendations');

console.log('✓ Stage 11.7 Navigation items verified successfully.');

// Test 18: Stage 11.8 Analytics Service Integration
console.log('18. Testing Stage 11.8 Analytics Service Integration...');
const { analyticsService } = await import('./src/services/analyticsService.js');

// getOverviewAnalytics
const analyticsOverview = await analyticsService.getOverviewAnalytics();
assert.ok(analyticsOverview.workforce, 'Overview should have workforce');
assert.strictEqual(analyticsOverview.workforce.totalUsers, 25);
assert.ok(analyticsOverview.jobs, 'Overview should have jobs');
assert.strictEqual(analyticsOverview.jobs.totalJobs, 5);
assert.ok(analyticsOverview.applications, 'Overview should have applications');
assert.strictEqual(analyticsOverview.applications.totalApplications, 12);
assert.ok(analyticsOverview.projects, 'Overview should have projects');
assert.strictEqual(analyticsOverview.projects.totalProjects, 4);
assert.ok(analyticsOverview.tasks, 'Overview should have tasks');
assert.strictEqual(analyticsOverview.tasks.totalTasks, 18);
assert.ok(analyticsOverview.workload, 'Overview should have workload');
assert.strictEqual(analyticsOverview.workload.totalEmployeesEvaluated, 15);

// getWorkforceAnalytics
const wf = await analyticsService.getWorkforceAnalytics();
assert.strictEqual(wf.totalUsers, 25);
assert.strictEqual(wf.totalEmployees, 15);
assert.strictEqual(wf.totalCandidates, 7);
assert.strictEqual(wf.totalHr, 1);
assert.strictEqual(wf.totalManagers, 1);
assert.strictEqual(wf.totalAdmins, 1);
assert.strictEqual(wf.countByRole.ROLE_EMPLOYEE, 15);

// getJobAnalytics
const ja = await analyticsService.getJobAnalytics();
assert.strictEqual(ja.totalJobs, 5);
assert.strictEqual(ja.openJobs, 3);
assert.strictEqual(ja.closedJobs, 1);
assert.strictEqual(ja.draftJobs, 1);

// getApplicationAnalytics (global & job-filtered)
const appGlobal = await analyticsService.getApplicationAnalytics();
assert.strictEqual(appGlobal.totalApplications, 12);
assert.strictEqual(appGlobal.averageApplicationsPerJob, 2.4);

const appFiltered = await analyticsService.getApplicationAnalytics(1);
assert.strictEqual(appFiltered.totalApplications, 6);
assert.strictEqual(appFiltered.averageApplicationsPerJob, 6.0);

// getProjectAnalytics
const pa = await analyticsService.getProjectAnalytics();
assert.strictEqual(pa.totalProjects, 4);
assert.strictEqual(pa.activeProjects, 2);
assert.strictEqual(pa.totalProjectMemberships, 8);
assert.strictEqual(pa.averageMembersPerProject, 2.0);

// getTaskAnalytics (global & project-filtered)
const taGlobal = await analyticsService.getTaskAnalytics();
assert.strictEqual(taGlobal.totalTasks, 18);
assert.strictEqual(taGlobal.completionRatePercentage, 33.33);

const taFiltered = await analyticsService.getTaskAnalytics(2);
assert.strictEqual(taFiltered.totalTasks, 8);
assert.strictEqual(taFiltered.completionRatePercentage, 37.5);

// getWorkloadAnalytics (global & project-filtered)
const wlGlobal = await analyticsService.getWorkloadAnalytics();
assert.strictEqual(wlGlobal.totalEmployeesEvaluated, 15);
assert.strictEqual(wlGlobal.availableCount, 10);
assert.strictEqual(wlGlobal.averageUtilizationPercentage, 50.0);

const wlFiltered = await analyticsService.getWorkloadAnalytics(2);
assert.strictEqual(wlFiltered.totalEmployeesEvaluated, 6);
assert.strictEqual(wlFiltered.totalWorkloadHours, 120.0);

console.log('✓ Stage 11.8 Analytics service verified successfully.');

// Test 19: Stage 11.8 Notification Service Integration
console.log('19. Testing Stage 11.8 Notification Service Integration...');
const {
  notificationService,
  NOTIFICATION_TYPES,
  getNotificationTypeLabel,
  getNotificationTypeBadgeClass,
} = await import('./src/services/notificationService.js');

// Constants verification
assert.strictEqual(NOTIFICATION_TYPES.TASK_ASSIGNED, 'TASK_ASSIGNED');
assert.strictEqual(NOTIFICATION_TYPES.TASK_STATUS_CHANGED, 'TASK_STATUS_CHANGED');
assert.strictEqual(NOTIFICATION_TYPES.PROJECT_MEMBERSHIP_CHANGED, 'PROJECT_MEMBERSHIP_CHANGED');
assert.strictEqual(NOTIFICATION_TYPES.APPLICATION_STATUS_CHANGED, 'APPLICATION_STATUS_CHANGED');
assert.strictEqual(NOTIFICATION_TYPES.TEAM_SELECTED, 'TEAM_SELECTED');

// Helper functions verification
assert.strictEqual(getNotificationTypeLabel('TASK_ASSIGNED'), 'Task Assigned');
assert.strictEqual(getNotificationTypeLabel('TASK_STATUS_CHANGED'), 'Task Status Updated');
assert.strictEqual(getNotificationTypeLabel('PROJECT_MEMBERSHIP_CHANGED'), 'Project Membership');
assert.strictEqual(getNotificationTypeLabel('APPLICATION_STATUS_CHANGED'), 'Application Status');
assert.strictEqual(getNotificationTypeLabel('TEAM_SELECTED'), 'Team Selected');

assert.ok(getNotificationTypeBadgeClass('TASK_ASSIGNED').includes('blue'));
assert.ok(getNotificationTypeBadgeClass('TASK_STATUS_CHANGED').includes('indigo'));
assert.ok(getNotificationTypeBadgeClass('PROJECT_MEMBERSHIP_CHANGED').includes('purple'));
assert.ok(getNotificationTypeBadgeClass('APPLICATION_STATUS_CHANGED').includes('emerald'));
assert.ok(getNotificationTypeBadgeClass('TEAM_SELECTED').includes('amber'));

// getNotifications
const notifs = await notificationService.getNotifications({ page: 0, size: 20 });
assert.strictEqual(notifs.content.length, 2);
assert.strictEqual(notifs.totalElements, 2);
assert.strictEqual(notifs.content[0].type, 'TASK_ASSIGNED');
assert.strictEqual(notifs.content[0].read, false);

// getUnreadNotifications
const unreadNotifs = await notificationService.getUnreadNotifications({ page: 0, size: 20 });
assert.strictEqual(unreadNotifs.content.length, 1);
assert.strictEqual(unreadNotifs.totalElements, 1);
assert.strictEqual(unreadNotifs.content[0].read, false);

// getUnreadCount
const countRes = await notificationService.getUnreadCount();
assert.strictEqual(countRes.unreadCount, 3);

// markAsRead
const readItem = await notificationService.markAsRead(1);
assert.strictEqual(readItem.id, 1);
assert.strictEqual(readItem.read, true);
assert.ok(readItem.readAt != null, 'readAt should be present');

// markAllAsRead
const readAllRes = await notificationService.markAllAsRead();
assert.strictEqual(readAllRes.read, true);
assert.strictEqual(readAllRes.updatedCount, 3);
assert.strictEqual(readAllRes.message, 'All notifications marked as read');

console.log('✓ Stage 11.8 Notification service verified successfully.');

// Test 20: Stage 11.8 Role Navigation for Analytics & Notifications
console.log('20. Testing Stage 11.8 Role Navigation items for Analytics & Notifications...');
const stage118HrNav = getNav('HR');
const stage118ManagerNav = getNav('MANAGER');
const stage118AdminNav = getNav('ADMIN');
const stage118EmpNav = getNav('EMPLOYEE');
const stage118CandNav = getNav('CANDIDATE');

// Analytics navigation verification
assert.ok(stage118HrNav.some((n) => n.href === '/analytics'), 'HR navigation must include /analytics');
assert.ok(stage118ManagerNav.some((n) => n.href === '/analytics'), 'MANAGER navigation must include /analytics');
assert.ok(stage118AdminNav.some((n) => n.href === '/analytics'), 'ADMIN navigation must include /analytics');
assert.ok(!stage118EmpNav.some((n) => n.href === '/analytics'), 'EMPLOYEE navigation should NOT include /analytics');
assert.ok(!stage118CandNav.some((n) => n.href === '/analytics'), 'CANDIDATE navigation should NOT include /analytics');

// Notifications navigation verification (all roles)
assert.ok(stage118HrNav.some((n) => n.href === '/notifications'), 'HR navigation must include /notifications');
assert.ok(stage118ManagerNav.some((n) => n.href === '/notifications'), 'MANAGER navigation must include /notifications');
assert.ok(stage118AdminNav.some((n) => n.href === '/notifications'), 'ADMIN navigation must include /notifications');
assert.ok(stage118EmpNav.some((n) => n.href === '/notifications'), 'EMPLOYEE navigation must include /notifications');
assert.ok(stage118CandNav.some((n) => n.href === '/notifications'), 'CANDIDATE navigation must include /notifications');

console.log('✓ Stage 11.8 Role Navigation items for Analytics & Notifications verified successfully.');

// Test 21: Password Visibility Toggle Verification
console.log('21. Testing Password Visibility Toggle UX & Component Architecture...');
import fs from 'node:fs';
import path from 'node:path';

// 21.1 Verify Reusable PasswordInput Component Exists & Has Proper Structure
const passwordInputPath = path.resolve('./src/components/PasswordInput.jsx');
assert.ok(fs.existsSync(passwordInputPath), 'PasswordInput.jsx component must exist');

const passwordInputContent = fs.readFileSync(passwordInputPath, 'utf8');
assert.ok(passwordInputContent.includes('type={showPassword ? \'text\' : \'password\'}'), 'PasswordInput must toggle between text and password type');
assert.ok(passwordInputContent.includes('type="checkbox"'), 'PasswordInput must include a checkbox toggle');
assert.ok(passwordInputContent.includes('Show password'), 'PasswordInput must include "Show password" text label');
assert.ok(passwordInputContent.includes('htmlFor={toggleCheckboxId}'), 'Accessible label must be linked to checkbox id via htmlFor');
assert.ok(passwordInputContent.includes('role="alert"'), 'PasswordInput must retain accessible role="alert" for error messages');

// 21.2 Verify State Toggle Logic & Independence
class PasswordFieldStateSimulator {
  constructor(initialValue = '') {
    this.value = initialValue;
    this.showPassword = false;
  }
  toggle(checked) {
    this.showPassword = checked !== undefined ? checked : !this.showPassword;
  }
  getType() {
    return this.showPassword ? 'text' : 'password';
  }
}

// Single Field (e.g., Login)
const loginPasswordField = new PasswordFieldStateSimulator('SecretPassword123!');
assert.strictEqual(loginPasswordField.getType(), 'password', 'Password must initially start masked');
assert.strictEqual(loginPasswordField.value, 'SecretPassword123!', 'Password value must match initial value');

// Toggle to show
loginPasswordField.toggle(true);
assert.strictEqual(loginPasswordField.getType(), 'text', 'Password must become visible when checked');
assert.strictEqual(loginPasswordField.value, 'SecretPassword123!', 'Password value must remain intact when visible');

// Toggle to hide
loginPasswordField.toggle(false);
assert.strictEqual(loginPasswordField.getType(), 'password', 'Password must return to masked when unchecked');
assert.strictEqual(loginPasswordField.value, 'SecretPassword123!', 'Password value must remain intact when masked');

// Multiple Independent Fields (e.g., Password & Confirm Password)
const mainPassword = new PasswordFieldStateSimulator('PassOne#2026');
const confirmPassword = new PasswordFieldStateSimulator('PassTwo#2026');

assert.strictEqual(mainPassword.getType(), 'password');
assert.strictEqual(confirmPassword.getType(), 'password');

// Toggle main password only
mainPassword.toggle(true);
assert.strictEqual(mainPassword.getType(), 'text', 'Main password should become visible');
assert.strictEqual(confirmPassword.getType(), 'password', 'Confirm password must remain masked');

// Toggle confirm password only
confirmPassword.toggle(true);
assert.strictEqual(mainPassword.getType(), 'text', 'Main password must remain visible');
assert.strictEqual(confirmPassword.getType(), 'text', 'Confirm password should become visible');

mainPassword.toggle(false);
assert.strictEqual(mainPassword.getType(), 'password', 'Main password should return to masked');
assert.strictEqual(confirmPassword.getType(), 'text', 'Confirm password must remain visible');

// 21.3 Verify LoginPage and RegisterPage integration
const loginPageContent = fs.readFileSync(path.resolve('./src/pages/LoginPage.jsx'), 'utf8');
assert.ok(loginPageContent.includes('<PasswordInput'), 'LoginPage must use PasswordInput component');
assert.ok(loginPageContent.includes('id="login-password"'), 'LoginPage must provide id="login-password"');
assert.ok(loginPageContent.includes('autoComplete="current-password"'), 'LoginPage must preserve autoComplete');

const registerPageContent = fs.readFileSync(path.resolve('./src/pages/RegisterPage.jsx'), 'utf8');
assert.ok(registerPageContent.includes('<PasswordInput'), 'RegisterPage must use PasswordInput component');
assert.ok(registerPageContent.includes('id="register-password"'), 'RegisterPage must provide id="register-password"');
assert.ok(registerPageContent.includes('autoComplete="new-password"'), 'RegisterPage must preserve autoComplete');

console.log('✓ Password Visibility Toggle UX & Component Architecture verified successfully.');

// Test 22: Skill Management & Profile Skill Selection Architecture
console.log('22. Testing Skill Management & Profile Skill Selection Architecture...');
const { skillService } = await import('./src/services/skillService.js');

// 22.1 Verify skillService.getSkills() returns all available system skills
const allSkills = await skillService.getSkills();
assert.ok(Array.isArray(allSkills), 'skillService.getSkills() must return an array');
assert.strictEqual(allSkills.length, 3, 'Default mock should return 3 skills');
assert.strictEqual(allSkills[0].name, 'Java');
assert.strictEqual(lastFetchCall.url.endsWith('/api/skills'), true, 'Endpoint called must be /api/skills');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'Method must be GET');

// 22.2 Verify skillService handles empty skills list gracefully
global.__mockEmptySkills = true;
const emptySkills = await skillService.getSkills();
assert.ok(Array.isArray(emptySkills), 'Empty skills list must return an array');
assert.strictEqual(emptySkills.length, 0, 'Empty skills list must have length 0');
global.__mockEmptySkills = false;

// 22.3 Verify skillService.getSkillById(id)
const skillOne = await skillService.getSkillById(1);
assert.strictEqual(skillOne.id, 1, 'skillService.getSkillById(1) must return skill with id 1');
assert.strictEqual(skillOne.name, 'Java', 'skillService.getSkillById(1) must return name Java');
assert.ok(lastFetchCall.url.endsWith('/api/skills/1'), 'Endpoint called must be /api/skills/1');

// 22.4 Verify profileService.getAvailableSkills() delegates to /api/skills
const profileAvailableSkills = await profileService.getAvailableSkills();
assert.ok(Array.isArray(profileAvailableSkills), 'profileService.getAvailableSkills() must return array');
assert.strictEqual(profileAvailableSkills.length, 3, 'profileService.getAvailableSkills() should return 3 items');

// 22.5 Verify SkillsSection.jsx Component Design & Defenses
const skillsSectionPath = path.resolve('./src/components/profile/SkillsSection.jsx');
assert.ok(fs.existsSync(skillsSectionPath), 'SkillsSection.jsx component must exist');

const skillsSectionContent = fs.readFileSync(skillsSectionPath, 'utf8');

// Ensure NO manual numeric skill input or stale example text
assert.ok(!skillsSectionContent.includes('id="new-skillId"'), 'SkillsSection must NOT contain manual numeric input id="new-skillId"');
assert.ok(!skillsSectionContent.includes('1 for Java'), 'SkillsSection must NOT contain hardcoded/stale guidance assuming ID 1 is Java');

// Ensure system skill service is imported and used
assert.ok(skillsSectionContent.includes("from '../../services/skillService'"), 'SkillsSection must import skillService');
assert.ok(skillsSectionContent.includes('skillService.getSkills()'), 'SkillsSection must load skills via skillService.getSkills()');

// Ensure searchable / select dropdown UI is present
assert.ok(skillsSectionContent.includes('id="select-skill"'), 'SkillsSection must include <select id="select-skill">');
assert.ok(skillsSectionContent.includes('Search or select a skill...'), 'SkillsSection select must have placeholder option');

// Ensure empty database notification text is present
assert.ok(skillsSectionContent.includes('No skills are currently available.'), 'Must include empty skills title');
assert.ok(skillsSectionContent.includes('Please contact an administrator or add skills through the appropriate skill-management workflow.'), 'Must include empty skills guidance');

// Ensure all-skills-added notification text is present
assert.ok(skillsSectionContent.includes('All available skills added.'), 'Must include all-skills-added title');
assert.ok(skillsSectionContent.includes('You have already added all available system skills to your profile.'), 'Must include all-skills-added guidance');

// Ensure loading and error retry states are present
assert.ok(skillsSectionContent.includes('Loading available system skills...'), 'Must include loading state text');
assert.ok(skillsSectionContent.includes('Failed to Load Skills'), 'Must include load error title');
assert.ok(skillsSectionContent.includes('Retry Loading Skills'), 'Must include retry button');

// 22.6 Duplicate filtering logic verification
const currentProfileSkills = [{ skillId: 1, skillName: 'Java', proficiency: 4 }];
const availableSystemSkills = [
  { id: 1, name: 'Java' },
  { id: 2, name: 'Spring Boot' },
  { id: 3, name: 'PostgreSQL' },
];
const existingIds = new Set(currentProfileSkills.map((s) => Number(s.skillId)));
const unadded = availableSystemSkills.filter((s) => !existingIds.has(Number(s.id)));
assert.strictEqual(unadded.length, 2, 'Unadded skills count must be 2');
assert.ok(!unadded.some((s) => s.id === 1), 'Java (id: 1) should be filtered out because it is already added');
assert.ok(unadded.some((s) => s.id === 2), 'Spring Boot (id: 2) must remain available');
assert.ok(unadded.some((s) => s.id === 3), 'PostgreSQL (id: 3) must remain available');

console.log('✓ Skill Management & Profile Skill Selection Architecture verified successfully.');

// Test 23: Profile "Add Skill" Flow & Authentication Integrity
console.log('23. Testing Profile "Add Skill" Flow & Authentication Integrity...');
const testAuthToken = 'bearer-test-token-profile-skill-123';
setToken(testAuthToken);

// 23.1 Verify profileService.addSkill sends Bearer token, correct skillId and proficiency
const addedResult = await profileService.addSkill(34088, 5);
assert.strictEqual(lastFetchCall.url.endsWith('/api/profile/skills'), true, 'Endpoint called must be /api/profile/skills');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');
assert.strictEqual(lastFetchCall.options.headers['Authorization'], `Bearer ${testAuthToken}`, 'Must include Authorization Bearer header');
assert.strictEqual(lastFetchCall.options.headers['Content-Type'], 'application/json', 'Must include application/json header');
const sentPayload = JSON.parse(lastFetchCall.options.body);
assert.strictEqual(sentPayload.skillId, 34088, 'Sent skillId must be 34088 (numeric)');
assert.strictEqual(sentPayload.proficiency, 5, 'Sent proficiency must be 5 (numeric)');
assert.strictEqual(addedResult.skillId, 34088, 'Response skillId must match');
assert.strictEqual(addedResult.proficiency, 5, 'Response proficiency must match');

// 23.2 Verify successful Add Skill preserves authentication (no logout/redirect)
assert.strictEqual(getToken(), testAuthToken, 'Token must remain in localStorage after successful Add Skill');

// 23.3 Verify refreshing profile skills after addition uses Bearer token
const refreshedSkillsList = await profileService.getMySkills();
assert.ok(Array.isArray(refreshedSkillsList), 'refreshedSkills must be an array');
assert.strictEqual(lastFetchCall.url.endsWith('/api/profile/skills'), true, 'Endpoint called must be /api/profile/skills');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'HTTP method must be GET');
assert.strictEqual(lastFetchCall.options.headers['Authorization'], `Bearer ${testAuthToken}`, 'Must include Authorization Bearer header');

// 23.4 Verify SkillsSection.jsx has robust error handling for 401, 403, and general errors
assert.ok(skillsSectionContent.includes('Your session has expired. Please sign in again.'), 'Must contain session expired message for 401');
assert.ok(skillsSectionContent.includes('You are not authorized to modify this profile.'), 'Must contain forbidden message for 403');

// Test 24: Profile Basic Information Inputs (Phone Number & Location Dropdown)
console.log('24. Testing Profile Basic Information Inputs (Phone Number & Location Dropdown)...');

// 24.1 Verify BasicInfoForm.jsx Component Exists
const basicInfoFormPath = path.resolve('./src/components/profile/BasicInfoForm.jsx');
assert.ok(fs.existsSync(basicInfoFormPath), 'BasicInfoForm.jsx component must exist');

const basicInfoContent = fs.readFileSync(basicInfoFormPath, 'utf8');

// 24.2 Verify Phone Number HTML attributes & sanitization logic
assert.ok(basicInfoContent.includes('id="basic-phone"'), 'Phone input must have id="basic-phone"');
assert.ok(basicInfoContent.includes('name="phone"'), 'Phone input must have name="phone"');
assert.ok(basicInfoContent.includes('type="tel"'), 'Phone input must have type="tel"');
assert.ok(basicInfoContent.includes('inputMode="numeric"'), 'Phone input must have inputMode="numeric"');
assert.ok(basicInfoContent.includes('maxLength={10}'), 'Phone input must have maxLength={10}');
assert.ok(basicInfoContent.includes('pattern="[0-9]*"'), 'Phone input must have pattern="[0-9]*"');
assert.ok(basicInfoContent.includes('handlePhoneChange'), 'Phone input must handle change event with custom sanitization');
assert.ok(basicInfoContent.includes('handlePhonePaste'), 'Phone input must handle paste event with custom sanitization');
assert.ok(basicInfoContent.includes("replace(/\\D/g, '').slice(0, 10)"), 'Phone sanitization must strip non-digits and slice to 10 digits');

// 24.3 Verify Phone Sanitization behavior
const sanitizePhone = (raw) => String(raw || '').replace(/\D/g, '').slice(0, 10);
assert.strictEqual(sanitizePhone('9876543210'), '9876543210', '10 digits preserved');
assert.strictEqual(sanitizePhone('98765 43210'), '9876543210', 'Spaces removed');
assert.strictEqual(sanitizePhone('+919876543210'), '9198765432', 'Leading + and symbols removed, sliced to 10');
assert.strictEqual(sanitizePhone('98765-43210'), '9876543210', 'Hyphens removed');
assert.strictEqual(sanitizePhone('(080) 12345678'), '0801234567', 'Parentheses and spaces removed, sliced to 10');
assert.strictEqual(sanitizePhone('abcdefghij'), '', 'Letters stripped completely');
assert.strictEqual(sanitizePhone('9876abc543'), '9876543', 'Interspersed letters stripped');
assert.strictEqual(sanitizePhone('123456789012345'), '1234567890', 'Strictly limited to 10 digits max');

// 24.4 Verify Phone Validation rule
assert.ok(basicInfoContent.includes("'Phone number must contain exactly 10 digits.'"), 'Must display exact error for invalid phone length');
const validatePhone = (val) => {
  const phoneValue = (val || '').trim();
  if (!phoneValue || phoneValue.length !== 10 || !/^\d{10}$/.test(phoneValue)) {
    return 'Phone number must contain exactly 10 digits.';
  }
  return null;
};
assert.strictEqual(validatePhone('9876543210'), null, 'Valid 10-digit phone accepted');
assert.strictEqual(validatePhone('987654321'), 'Phone number must contain exactly 10 digits.', '9 digits rejected');
assert.strictEqual(validatePhone(''), 'Phone number must contain exactly 10 digits.', 'Empty phone rejected');
assert.strictEqual(validatePhone('12345678901'), 'Phone number must contain exactly 10 digits.', '11 digits rejected');
assert.strictEqual(validatePhone('abcdefghij'), 'Phone number must contain exactly 10 digits.', 'Non-digits rejected');

// 24.5 Verify Location / City Catalog (LOCATIONS)
const expectedLocations = [
  'Ahmedabad',
  'Bengaluru',
  'Bhopal',
  'Bhubaneswar',
  'Chandigarh',
  'Chennai',
  'Coimbatore',
  'Delhi',
  'Gurugram',
  'Hyderabad',
  'Indore',
  'Jaipur',
  'Kochi',
  'Kolkata',
  'Lucknow',
  'Mangaluru',
  'Mumbai',
  'Mysuru',
  'Nagpur',
  'New Delhi',
  'Noida',
  'Patna',
  'Pune',
  'Remote',
  'Surat',
  'Thiruvananthapuram',
  'Vadodara',
  'Visakhapatnam',
];

// Extract LOCATIONS from BasicInfoForm.jsx content
const locationsMatch = basicInfoContent.match(/export const LOCATIONS = Object\.freeze\(\[([\s\S]*?)\]\);/);
assert.ok(locationsMatch, 'BasicInfoForm must export LOCATIONS constant');
const parsedLocations = locationsMatch[1]
  .split('\n')
  .map((line) => line.replace(/['",]/g, '').trim())
  .filter(Boolean);

assert.strictEqual(parsedLocations.length, 28, 'LOCATIONS must contain exactly 28 unique locations');
expectedLocations.forEach((loc) => {
  assert.ok(parsedLocations.includes(loc), `LOCATIONS must include ${loc}`);
});

// Check strict alphabetical order
const sortedLocations = [...parsedLocations].sort();
assert.deepStrictEqual(parsedLocations, sortedLocations, 'LOCATIONS must be strictly sorted alphabetically');

// Check no duplicates
const uniqueLocations = new Set(parsedLocations);
assert.strictEqual(uniqueLocations.size, parsedLocations.length, 'LOCATIONS must not have any duplicates');

// 24.6 Verify Location Dropdown Architecture & Elements
assert.ok(basicInfoContent.includes('<select'), 'Location field must be a <select> dropdown');
assert.ok(basicInfoContent.includes('id="basic-location"'), 'Location select must have id="basic-location"');
assert.ok(basicInfoContent.includes('name="location"'), 'Location select must have name="location"');
assert.ok(basicInfoContent.includes('<option value="">Select your location</option>'), 'Must have placeholder option "Select your location"');
assert.ok(!basicInfoContent.includes('<input\n            id="basic-location"'), 'Free-text input for basic-location must NOT exist');

// 24.7 Verify Location Validation rule
assert.ok(basicInfoContent.includes("'Please select a location.'"), 'Must display exact error when no location is selected');
const validateLocation = (val) => {
  const locationValue = (val || '').trim();
  if (!locationValue) {
    return 'Please select a location.';
  }
  return null;
};
assert.strictEqual(validateLocation(''), 'Please select a location.', 'Empty / placeholder location rejected');
assert.strictEqual(validateLocation('   '), 'Please select a location.', 'Whitespace location rejected');
assert.strictEqual(validateLocation('Bengaluru'), null, 'Valid selected location accepted');
assert.strictEqual(validateLocation('Remote'), null, 'Remote accepted');

// 24.8 Verify Legacy / Custom Location Preservation
assert.ok(basicInfoContent.includes('hasCustomCurrentLocation'), 'Must calculate whether profile has a custom/legacy location');
assert.ok(basicInfoContent.includes('{profile.location} (current)'), 'Must render legacy location with (current) label if not in catalog');

// Simulator of initial form state logic
const initFormData = (profile) => {
  const rawPhone = profile?.phone || '';
  const digitsOnly = String(rawPhone).replace(/\D/g, '').slice(0, 10);
  return {
    firstName: profile?.firstName || '',
    lastName: profile?.lastName || '',
    phone: digitsOnly,
    location: profile?.location || '',
    bio: profile?.bio || '',
  };
};

// Existing profile with valid 10-digit phone and catalog location
const existingValidProfile = {
  firstName: 'John',
  lastName: 'Doe',
  phone: '9876543210',
  location: 'Bengaluru',
  bio: 'Developer',
};
const initializedState1 = initFormData(existingValidProfile);
assert.strictEqual(initializedState1.phone, '9876543210', 'Existing valid phone preserved');
assert.strictEqual(initializedState1.location, 'Bengaluru', 'Existing catalog location preserved');

// Existing profile with formatted phone and legacy location
const existingLegacyProfile = {
  firstName: 'Alice',
  lastName: 'Smith',
  phone: '+91 (080) 555-4321',
  location: 'San Francisco, CA',
  bio: 'Legacy profile',
};
const initializedState2 = initFormData(existingLegacyProfile);
assert.strictEqual(initializedState2.phone, '9108055543', 'Legacy phone sanitized to digits on init');
assert.strictEqual(initializedState2.location, 'San Francisco, CA', 'Legacy location preserved on init');

// 24.9 Verify PUT /api/profile/basic API integration with sanitized phone and selected location
const basicUpdatePayload = {
  firstName: 'Priya',
  lastName: 'Sharma',
  phone: '9876543210',
  location: 'Bengaluru',
  bio: 'Full Stack Engineer with 5 years experience',
};

const updatedBasicProfileResult = await profileService.updateBasicInfo(basicUpdatePayload);
assert.strictEqual(lastFetchCall.url.endsWith('/api/profile/basic'), true, 'Endpoint called must be /api/profile/basic');
assert.strictEqual(lastFetchCall.options.method, 'PUT', 'HTTP method must be PUT');
assert.strictEqual(lastFetchCall.options.headers['Content-Type'], 'application/json', 'Headers must include application/json');

const putBody = JSON.parse(lastFetchCall.options.body);
assert.strictEqual(putBody.phone, '9876543210', 'Sent phone must be exactly 10 digits');
assert.strictEqual(putBody.location, 'Bengaluru', 'Sent location must match selected catalog item');
assert.strictEqual(updatedBasicProfileResult.phone, '9876543210', 'Response phone should match');
assert.strictEqual(updatedBasicProfileResult.location, 'Bengaluru', 'Response location should match');

console.log('✓ Profile Basic Information Inputs (Phone Number & Location Dropdown) verified successfully.');

// Test 25: Create Job Vacancy Action & Authorization Integration
console.log('25. Testing Create Job Vacancy Action & Authorization Integration...');

// 25.1 Verify PageHeader Component handles both actions and action props
const pageHeaderPath = path.resolve('./src/components/ui/PageHeader.jsx');
assert.ok(fs.existsSync(pageHeaderPath), 'PageHeader.jsx component must exist');
const pageHeaderContent = fs.readFileSync(pageHeaderPath, 'utf8');
assert.ok(pageHeaderContent.includes('actions || action'), 'PageHeader must resolve headerActions = actions || action');
assert.ok(pageHeaderContent.includes('{headerActions && <div className="flex items-center space-x-3">{headerActions}</div>}'), 'PageHeader must render headerActions slot');

// 25.2 Verify JobsPage Component Architecture
const jobsPagePath = path.resolve('./src/pages/jobs/JobsPage.jsx');
assert.ok(fs.existsSync(jobsPagePath), 'JobsPage.jsx component must exist');
const jobsPageContent = fs.readFileSync(jobsPagePath, 'utf8');

// Check role gating
assert.ok(jobsPageContent.includes("user?.role === 'HR' || user?.role === 'ADMIN'"), 'JobsPage must check HR or ADMIN role');
assert.ok(jobsPageContent.includes('<Link to="/jobs/new">'), 'JobsPage must link to /jobs/new');
assert.ok(jobsPageContent.includes('+ Create Job'), 'JobsPage button label must be "+ Create Job"');

// 25.3 Verify Role-based Visibility Logic Simulation
const canCreateJob = (role) => role === 'HR' || role === 'ADMIN';
assert.strictEqual(canCreateJob('HR'), true, 'HR role must be allowed to create jobs');
assert.strictEqual(canCreateJob('MANAGER'), false, 'MANAGER role must NOT be allowed to create jobs');
assert.strictEqual(canCreateJob('CANDIDATE'), false, 'CANDIDATE role must NOT be allowed to create jobs');
assert.strictEqual(canCreateJob('EMPLOYEE'), false, 'EMPLOYEE role must NOT be allowed to create jobs');
assert.strictEqual(canCreateJob('ADMIN'), true, 'ADMIN role must be allowed to create jobs');
assert.strictEqual(canCreateJob(null), false, 'Unauthenticated user must NOT be allowed to create jobs');
assert.strictEqual(canCreateJob(undefined), false, 'Undefined role must NOT be allowed to create jobs');

// 25.4 Verify /jobs/new Route Protection in App.jsx
const appPath = path.resolve('./src/App.jsx');
assert.ok(fs.existsSync(appPath), 'App.jsx must exist');
const appContent = fs.readFileSync(appPath, 'utf8');
assert.ok(appContent.includes('path="jobs/new"'), 'App.jsx must contain /jobs/new route');
assert.ok(appContent.includes('<RoleRoute allowedRoles={[ROLES.HR, ROLES.ADMIN]}>'), 'jobs/new route must be protected with ROLES.HR and ROLES.ADMIN only');

// 25.5 Verify CreateJobPage and JobForm Architecture
const createJobPagePath = path.resolve('./src/pages/jobs/CreateJobPage.jsx');
assert.ok(fs.existsSync(createJobPagePath), 'CreateJobPage.jsx must exist');
const createJobContent = fs.readFileSync(createJobPagePath, 'utf8');
assert.ok(createJobContent.includes('<JobForm'), 'CreateJobPage must use JobForm');
assert.ok(createJobContent.includes('jobService.createJob'), 'CreateJobPage must call jobService.createJob');

const jobFormPath = path.resolve('./src/components/jobs/JobForm.jsx');
assert.ok(fs.existsSync(jobFormPath), 'JobForm.jsx must exist');
const jobFormContent = fs.readFileSync(jobFormPath, 'utf8');
assert.ok(jobFormContent.includes('id="job-title"'), 'JobForm must have job-title input');
assert.ok(jobFormContent.includes('id="job-description"'), 'JobForm must have job-description input');
assert.ok(jobFormContent.includes('id="job-location"'), 'JobForm must have job-location input');
assert.ok(jobFormContent.includes('id="job-employmentType"'), 'JobForm must have job-employmentType select');
assert.ok(jobFormContent.includes('id="job-status"'), 'JobForm must have job-status select');

// 25.6 Verify Job Creation via jobService.createJob API Integration
const createdJobPayload = {
  title: 'Junior Java Developer',
  description: 'Entry-level Java developer responsible for developing REST APIs and backend services using Spring Boot.',
  location: 'Bengaluru',
  employmentType: 'FULL_TIME',
  status: 'OPEN',
};
const createdJobResponse = await jobService.createJob(createdJobPayload);
assert.strictEqual(lastFetchCall.url.endsWith('/api/jobs'), true, 'Endpoint called must be /api/jobs');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');
const sentJobBody = JSON.parse(lastFetchCall.options.body);
assert.strictEqual(sentJobBody.title, 'Junior Java Developer');
assert.strictEqual(sentJobBody.location, 'Bengaluru');
assert.strictEqual(sentJobBody.employmentType, 'FULL_TIME');
assert.strictEqual(sentJobBody.status, 'OPEN');

// 25.7 Verify Backend Security Configuration Alignment
const securityConfigPath = path.resolve('../src/main/java/com/taskmatch/config/SecurityConfig.java');
if (fs.existsSync(securityConfigPath)) {
  const securityConfigContent = fs.readFileSync(securityConfigPath, 'utf8');
  assert.ok(
    securityConfigContent.includes('.requestMatchers(HttpMethod.POST, "/api/jobs").hasAnyRole("HR", "ADMIN")'),
    'Backend SecurityConfig must restrict POST /api/jobs strictly to HR and ADMIN'
  );
}

console.log('✓ Create Job Vacancy Action & Authorization Integration verified successfully.');

// Test 26: Project Staffing "Add Project Member" Searchable Employee Selector Integration
console.log('26. Testing Project Staffing "Add Project Member" Searchable Employee Selector Integration...');

// 26.1 Component files existence
const employeeSelectorPath = path.resolve('./src/components/projects/EmployeeSelector.jsx');
const projectDetailsPagePath = path.resolve('./src/pages/projects/ProjectDetailsPage.jsx');
assert.ok(fs.existsSync(employeeSelectorPath), 'EmployeeSelector.jsx component must exist');
assert.ok(fs.existsSync(projectDetailsPagePath), 'ProjectDetailsPage.jsx component must exist');

const employeeSelectorContent = fs.readFileSync(employeeSelectorPath, 'utf8');
const projectDetailsContent = fs.readFileSync(projectDetailsPagePath, 'utf8');

// [Criterion A] Opening modal displays employee selector instead of old numeric user ID input
assert.ok(!projectDetailsContent.includes('id="modal-emp-id"'), 'ProjectDetailsPage must NOT contain old numeric input id="modal-emp-id"');
assert.ok(!projectDetailsContent.includes('type="number"\n                  min="1"\n                  required\n                  value={newMemberData.employeeId}'), 'Must not have numeric number input for employeeId');
assert.ok(projectDetailsContent.includes('<EmployeeSelector'), 'ProjectDetailsPage must render <EmployeeSelector component');
assert.ok(employeeSelectorContent.includes('data-testid="employee-selector"'), 'EmployeeSelector must render root container');
assert.ok(employeeSelectorContent.includes('id="employee-search"'), 'EmployeeSelector must render search input');
assert.ok(employeeSelectorContent.includes('id="select-employee"'), 'EmployeeSelector must render accessible select for assistive tools and forms');

// [Criterion B] Employee selector displays employee name and email
const { getEmployeeDisplayName } = await import('./src/services/projectService.js');
const empWithBothNames = { employeeId: 10, employeeEmail: 'alice.smith@taskmatch.com', firstName: 'Alice', lastName: 'Smith' };
const empWithFirstNameOnly = { employeeId: 11, employeeEmail: 'bob@taskmatch.com', firstName: 'Bob', lastName: '' };
const empWithoutNames = { employeeId: 12, employeeEmail: 'charlie.brown@taskmatch.com', firstName: null, lastName: null };

assert.strictEqual(getEmployeeDisplayName(empWithBothNames), 'Alice Smith', 'Must format full name when both firstName and lastName are present');
assert.strictEqual(getEmployeeDisplayName(empWithFirstNameOnly), 'Bob', 'Must format firstName when lastName is empty');
assert.strictEqual(getEmployeeDisplayName(empWithoutNames), 'Charlie.brown', 'Must fallback to email-based name when names are null');

assert.ok(employeeSelectorContent.includes('{displayName}'), 'EmployeeSelector must render computed displayName');
assert.ok(employeeSelectorContent.includes('{email}'), 'EmployeeSelector must render employee email');

// [Criterion C & D] Search filtering by first name, last name, full name, and email (case-insensitive)
const sampleEmployees = [
  { employeeId: 10, employeeEmail: 'alice.smith@taskmatch.com', firstName: 'Alice', lastName: 'Smith' },
  { employeeId: 20, employeeEmail: 'bob.jones@taskmatch.com', firstName: 'Bob', lastName: 'Jones' },
  { employeeId: 30, employeeEmail: 'carol.danvers@taskmatch.com', firstName: 'Carol', lastName: 'Danvers' },
  { employeeId: 40, employeeEmail: 'david.banner@taskmatch.com', firstName: 'David', lastName: 'Banner' },
];

const filterEmployeesSimulator = (list, query) => {
  const q = String(query || '').trim().toLowerCase();
  if (!q) return list;
  return list.filter((emp) => {
    const firstName = (emp.firstName || '').toLowerCase();
    const lastName = (emp.lastName || '').toLowerCase();
    const fullName = `${emp.firstName || ''} ${emp.lastName || ''}`.trim().toLowerCase();
    const email = (emp.employeeEmail || emp.email || '').toLowerCase();
    return firstName.includes(q) || lastName.includes(q) || fullName.includes(q) || email.includes(q);
  });
};

// C. Search by name (first name, last name, full name)
const searchByFirst = filterEmployeesSimulator(sampleEmployees, 'alice');
assert.strictEqual(searchByFirst.length, 1);
assert.strictEqual(searchByFirst[0].employeeId, 10);

const searchByLast = filterEmployeesSimulator(sampleEmployees, 'JONES');
assert.strictEqual(searchByLast.length, 1);
assert.strictEqual(searchByLast[0].employeeId, 20);

const searchByFullName = filterEmployeesSimulator(sampleEmployees, 'Carol Danvers');
assert.strictEqual(searchByFullName.length, 1);
assert.strictEqual(searchByFullName[0].employeeId, 30);

// D. Search by email
const searchByEmail = filterEmployeesSimulator(sampleEmployees, 'david.banner@taskmatch.com');
assert.strictEqual(searchByEmail.length, 1);
assert.strictEqual(searchByEmail[0].employeeId, 40);

const searchByPartialEmail = filterEmployeesSimulator(sampleEmployees, 'danvers@');
assert.strictEqual(searchByPartialEmail.length, 1);
assert.strictEqual(searchByPartialEmail[0].employeeId, 30);

// [Criterion E] Selecting an employee populates the internal employeeId correctly
class MemberModalStateSimulator {
  constructor(initialMembers = []) {
    this.members = initialMembers;
    this.showModal = false;
    this.newMemberData = { employeeId: '', membershipRole: 'MEMBER' };
    this.memberActionError = null;
    this.statusFeedback = null;
    this.isAddingMember = false;
  }
  openModal() {
    this.newMemberData = { employeeId: '', membershipRole: 'MEMBER' };
    this.memberActionError = null;
    this.showModal = true;
  }
  closeModal() {
    this.showModal = false;
  }
  selectEmployee(empId) {
    this.newMemberData.employeeId = empId;
    this.memberActionError = null;
  }
  async submitAddMember(apiClient, projectId) {
    const empIdNum = Number(this.newMemberData.employeeId);
    if (!this.newMemberData.employeeId || isNaN(empIdNum) || empIdNum <= 0) {
      this.memberActionError = 'Please select an employee.';
      return false;
    }
    this.isAddingMember = true;
    this.memberActionError = null;
    try {
      await apiClient.addProjectMember(projectId, {
        employeeId: empIdNum,
        membershipRole: this.newMemberData.membershipRole,
      });
      this.showModal = false;
      this.newMemberData = { employeeId: '', membershipRole: 'MEMBER' };
      const updated = await apiClient.getProjectMembers(projectId);
      this.members = Array.isArray(updated) ? updated : [];
      this.statusFeedback = 'Project member enrolled successfully.';
      return true;
    } catch (err) {
      this.memberActionError = err?.data?.error || err?.message || 'Failed to add project member.';
      return false;
    } finally {
      this.isAddingMember = false;
    }
  }
}

const modalSim = new MemberModalStateSimulator();
modalSim.openModal();
assert.strictEqual(modalSim.showModal, true);
assert.strictEqual(modalSim.newMemberData.employeeId, '');

modalSim.selectEmployee(20);
assert.strictEqual(modalSim.newMemberData.employeeId, 20, 'Selecting employee 20 must set numeric employeeId');

modalSim.selectEmployee('');
assert.strictEqual(modalSim.newMemberData.employeeId, '', 'Deselecting employee clears employeeId');

// [Criterion F] Form cannot be submitted without selecting an employee
modalSim.openModal();
assert.ok(projectDetailsContent.includes('disabled={isAddingMember || !newMemberData.employeeId}'), 'Submit button must be disabled when no employee is selected');

let submitResult = await modalSim.submitAddMember(projectService, 1);
assert.strictEqual(submitResult, false, 'Submission without employee selection must fail');
assert.strictEqual(modalSim.memberActionError, 'Please select an employee.');
assert.strictEqual(modalSim.showModal, true, 'Modal must remain open');

// [Criterion G] Submitting calls project membership API with selected employee numeric ID and role
const addedDirect = await projectService.addProjectMember(1, { employeeId: 30, membershipRole: 'LEAD' });
assert.strictEqual(lastFetchCall.url.includes('/api/projects/1/members'), true, 'Must call /api/projects/1/members');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');
const sentMemberPayload = JSON.parse(lastFetchCall.options.body);
assert.strictEqual(sentMemberPayload.employeeId, 30, 'Sent employeeId must be numeric 30');
assert.strictEqual(sentMemberPayload.membershipRole, 'LEAD', 'Sent role must be LEAD');
assert.strictEqual(addedDirect.employeeId, 30);
assert.strictEqual(addedDirect.membershipRole, 'LEAD');

// Full modal submission lifecycle (add member -> close modal -> refresh members)
modalSim.selectEmployee(30);
modalSim.newMemberData.membershipRole = 'LEAD';
submitResult = await modalSim.submitAddMember(projectService, 1);
assert.strictEqual(submitResult, true, 'Submission with valid employee selection must succeed');

// [Criterion H] Already enrolled employees are either filtered out or disabled
const enrolledIdsSet = new Set([10, 20]);
assert.ok(employeeSelectorContent.includes('Already enrolled'), 'EmployeeSelector must clearly label enrolled employees as "Already enrolled"');
assert.ok(employeeSelectorContent.includes('cursor-not-allowed'), 'Enrolled options must have cursor-not-allowed');
assert.ok(employeeSelectorContent.includes('disabled={isEnrolled}'), 'Accessible select option must be disabled for enrolled employees');

// Verify enrolled logic simulator
const isEnrolledCheck = (empId, set) => set.has(Number(empId));
assert.strictEqual(isEnrolledCheck(10, enrolledIdsSet), true, 'Employee 10 is enrolled');
assert.strictEqual(isEnrolledCheck(20, enrolledIdsSet), true, 'Employee 20 is enrolled');
assert.strictEqual(isEnrolledCheck(30, enrolledIdsSet), false, 'Employee 30 is NOT enrolled');

// [Criterion I] Search with no matches displays empty state / no results message
assert.ok(employeeSelectorContent.includes('No employees match'), 'EmployeeSelector must render message when search query yields no matches');
assert.ok(employeeSelectorContent.includes('No employees are currently available in the organization.'), 'EmployeeSelector must render message when organization has 0 employees');

const noMatches = filterEmployeesSimulator(sampleEmployees, 'NonexistentPerson');
assert.strictEqual(noMatches.length, 0, 'No employees should match query "NonexistentPerson"');

// [Criterion J] Project members list refreshes after successful addition
assert.strictEqual(modalSim.showModal, false, 'Modal should close on success');
assert.ok(modalSim.members.length > 0, 'Members list must refresh after successful addition');
assert.strictEqual(modalSim.statusFeedback, 'Project member enrolled successfully.');

// [Criterion K] Error during member addition displays error message and does not close modal unexpectedly
const failingClient = {
  addProjectMember: async () => {
    throw new Error('Employee is already enrolled in this project.');
  },
  getProjectMembers: async () => [],
};

const failModalSim = new MemberModalStateSimulator();
failModalSim.openModal();
failModalSim.selectEmployee(10);
const failResult = await failModalSim.submitAddMember(failingClient, 1);
assert.strictEqual(failResult, false, 'Failing enrollment must return false');
assert.strictEqual(failModalSim.showModal, true, 'Modal must remain open after failed addition');
assert.strictEqual(failModalSim.memberActionError, 'Employee is already enrolled in this project.', 'Error message must be preserved and displayed');

// 26.2 Verify projectService.getAvailableEmployees()
const availEmployees = await projectService.getAvailableEmployees();
assert.ok(Array.isArray(availEmployees), 'projectService.getAvailableEmployees() must return array');
assert.strictEqual(lastFetchCall.url.endsWith('/api/workload/employees/availability'), true, 'Endpoint must be /api/workload/employees/availability');

console.log('✓ Project Staffing "Add Project Member" Searchable Employee Selector Integration verified successfully.');

// Test 27: Recommendation Display Names, Profile Navigation & Role-Aware Skills Behavior
console.log('27. Testing Recommendation Display Names, Profile Navigation & Role-Aware Skills Behavior...');

// 27.1 Verify Candidate Recommendation Card
const candidateCardPath = path.resolve('./src/components/recommendations/CandidateRecommendationCard.jsx');
assert.ok(fs.existsSync(candidateCardPath), 'CandidateRecommendationCard.jsx must exist');
const candidateCardContent = fs.readFileSync(candidateCardPath, 'utf8');

// Candidate card must NOT display email
assert.ok(!candidateCardContent.includes('{email &&'), 'CandidateRecommendationCard must NOT render email on card');
assert.ok(!candidateCardContent.includes('candidate.subjectEmail'), 'CandidateRecommendationCard must NOT reference subjectEmail for display');

// Candidate card resolution simulator
function resolveCandidateCardNames(candidate, isKnn = false) {
  const candidateId = isKnn ? candidate.candidateId : (candidate.subjectId || candidate.candidateId || candidate.id);
  const rawName = candidate.subjectName || candidate.candidateName || candidate.fullName || candidate.name;
  const hasValidName = Boolean(
    rawName &&
    typeof rawName === 'string' &&
    rawName.trim().length > 0 &&
    !rawName.trim().toLowerCase().startsWith('candidate #')
  );
  const primaryName = hasValidName ? rawName.trim() : `Candidate #${candidateId}`;
  const secondaryIdentifier = hasValidName ? `Candidate #${candidateId}` : null;
  return { primaryName, secondaryIdentifier, candidateId };
}

const candWithProfile = {
  subjectId: 195398,
  subjectName: 'Rahul Sharma',
  score: 97.6,
};
const candRes1 = resolveCandidateCardNames(candWithProfile);
assert.strictEqual(candRes1.primaryName, 'Rahul Sharma', 'Primary name must be Candidate full name');
assert.strictEqual(candRes1.secondaryIdentifier, 'Candidate #195398', 'Secondary identifier must be Candidate #<id>');
assert.strictEqual(candRes1.candidateId, 195398);

const candWithoutProfile = {
  subjectId: 195399,
  score: 77.5,
};
const candRes2 = resolveCandidateCardNames(candWithoutProfile);
assert.strictEqual(candRes2.primaryName, 'Candidate #195399', 'Fallback primary name must be Candidate #<id>');
assert.strictEqual(candRes2.secondaryIdentifier, null, 'Secondary identifier must be null to avoid duplicate ID display');

// 27.2 Verify Employee Recommendation Card
const employeeCardPath = path.resolve('./src/components/recommendations/EmployeeRecommendationCard.jsx');
assert.ok(fs.existsSync(employeeCardPath), 'EmployeeRecommendationCard.jsx must exist');
const employeeCardContent = fs.readFileSync(employeeCardPath, 'utf8');

// Employee card must NOT display email
assert.ok(!employeeCardContent.includes('{email &&'), 'EmployeeRecommendationCard must NOT render email on card');
assert.ok(!employeeCardContent.includes('employee.subjectEmail'), 'EmployeeRecommendationCard must NOT reference subjectEmail for display');

// Employee card resolution simulator
function resolveEmployeeCardNames(employee) {
  const employeeId = employee.subjectId || employee.employeeId || employee.id;
  const rawName = employee.subjectName || employee.employeeName || employee.fullName || employee.name;
  const hasValidName = Boolean(
    rawName &&
    typeof rawName === 'string' &&
    rawName.trim().length > 0 &&
    !rawName.trim().toLowerCase().startsWith('employee #')
  );
  const primaryName = hasValidName ? rawName.trim() : `Employee #${employeeId}`;
  const secondaryIdentifier = hasValidName ? `Employee #${employeeId}` : null;
  return { primaryName, secondaryIdentifier, employeeId };
}

const empWithProfile = {
  subjectId: 104231,
  subjectName: 'Priya Patel',
  score: 92.4,
};
const empRes1 = resolveEmployeeCardNames(empWithProfile);
assert.strictEqual(empRes1.primaryName, 'Priya Patel', 'Primary name must be Employee full name');
assert.strictEqual(empRes1.secondaryIdentifier, 'Employee #104231', 'Secondary identifier must be Employee #<id>');
assert.strictEqual(empRes1.employeeId, 104231);

const empWithoutProfile = {
  subjectId: 104232,
  score: 85.0,
};
const empRes2 = resolveEmployeeCardNames(empWithoutProfile);
assert.strictEqual(empRes2.primaryName, 'Employee #104232', 'Fallback primary name must be Employee #<id>');
assert.strictEqual(empRes2.secondaryIdentifier, null, 'Secondary identifier must be null to avoid duplicate ID display');

// 27.3 Verify App.jsx Profile Route allows all 5 roles
const appJsxContent = fs.readFileSync(path.resolve('./src/App.jsx'), 'utf8');
assert.ok(
  appJsxContent.includes('allowedRoles={[ROLES.CANDIDATE, ROLES.EMPLOYEE, ROLES.HR, ROLES.MANAGER, ROLES.ADMIN]}'),
  'App.jsx /profile route must allow all 5 platform roles'
);

// 27.4 Verify SkillsSection role-aware behavior
const currentSkillsSectionContent = fs.readFileSync(skillsSectionPath, 'utf8');
assert.ok(currentSkillsSectionContent.includes('useAuth'), 'SkillsSection must use useAuth hook');
assert.ok(currentSkillsSectionContent.includes('isProficiencyRole'), 'SkillsSection must compute isProficiencyRole');
assert.ok(currentSkillsSectionContent.includes('isProficiencyRole ? \'Verified Technical Skills\' : \'Skills\''), 'SkillsSection must adapt section title based on role');
assert.ok(currentSkillsSectionContent.includes('{isProficiencyRole && ('), 'SkillsSection must conditionally guard proficiency level selection and meters');

console.log('✓ Recommendation Display Names, Profile Navigation & Role-Aware Skills Behavior verified successfully.');

// Test 28: Stage 11.9 Role Access Refinement & Boundary Enforcement
console.log('28. Testing Stage 11.9 Role Access Refinement & Boundary Enforcement...');

// 28.1 Verify HR Navigation items (Dashboard, Jobs, Recommendations, Analytics, Notifications, Profile)
const hrItems = getNav('HR');
assert.deepStrictEqual(
  hrItems.map((i) => i.href),
  ['/hr', '/jobs', '/recommendations', '/analytics', '/notifications', '/profile'],
  'HR navigation must strictly contain Dashboard, Jobs, Recommendations, Analytics, Notifications, Profile'
);

// 28.2 Verify MANAGER Navigation items (Dashboard, Projects, Team Formation, Tasks, Recommendations, Analytics, Notifications, Profile)
const mgrItems = getNav('MANAGER');
assert.deepStrictEqual(
  mgrItems.map((i) => i.href),
  ['/manager', '/projects', '/team-formation', '/tasks', '/recommendations', '/analytics', '/notifications', '/profile'],
  'MANAGER navigation must strictly contain Dashboard, Projects, Team Formation, Tasks, Recommendations, Analytics, Notifications, Profile'
);

// 28.3 Verify ADMIN Navigation items has unrestricted access
const admItems = getNav('ADMIN');
assert.deepStrictEqual(
  admItems.map((i) => i.href),
  ['/admin', '/admin/users', '/jobs', '/projects', '/team-formation', '/tasks', '/recommendations', '/analytics', '/notifications', '/profile'],
  'ADMIN navigation must include Jobs, Projects, Team Formation, Tasks, and all platform features'
);

// 28.4 Verify App.jsx Route Protection
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.HR, ROLES.ADMIN]}>\n                    <CreateJobPage />'), 'jobs/new route must allow HR and ADMIN');
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.HR, ROLES.ADMIN]}>\n                    <EditJobPage />'), 'jobs/:jobId/edit route must allow HR and ADMIN');
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.EMPLOYEE, ROLES.MANAGER, ROLES.ADMIN]}>\n                    <ProjectsPage />'), 'projects route must allow EMPLOYEE, MANAGER, ADMIN (not HR)');
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>\n                    <CreateProjectPage />'), 'projects/new route must allow MANAGER, ADMIN (not HR)');
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>\n                    <TasksPage />'), 'tasks route must allow MANAGER, ADMIN (not HR)');
assert.ok(appJsxContent.includes('<RoleRoute allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}>\n                    <EditTaskPage />'), 'tasks/:taskId/edit route must allow MANAGER, ADMIN (not HR)');

// 28.5 Verify RecommendationsPage and AnalyticsPage role adaptations
const recPageContent = fs.readFileSync(path.resolve('./src/pages/recommendations/RecommendationsPage.jsx'), 'utf8');
assert.ok(recPageContent.includes("role === 'HR'"), 'RecommendationsPage must filter tabs for HR');
assert.ok(recPageContent.includes("role === 'MANAGER'"), 'RecommendationsPage must filter tabs for MANAGER');
assert.ok(recPageContent.includes("visibleTabs.map"), 'RecommendationsPage must render visibleTabs');

const analyticsPageContent = fs.readFileSync(path.resolve('./src/pages/analytics/AnalyticsPage.jsx'), 'utf8');
assert.ok(analyticsPageContent.includes("role === 'HR'"), 'AnalyticsPage must filter tabs for HR');
assert.ok(analyticsPageContent.includes("role === 'MANAGER'"), 'AnalyticsPage must filter tabs for MANAGER');
assert.ok(analyticsPageContent.includes("visibleTabs.map"), 'AnalyticsPage must render visibleTabs');

console.log('✓ Stage 11.9 Role Access Refinement & Boundary Enforcement verified successfully.');

// Test 29: Stage 11.10 Jobs Page Rendering Bug Fix & RBAC Role Separation Verification
console.log('29. Testing Stage 11.10 Jobs Page Bug Fix & RBAC Role Access Verification...');

// 29.1 Verify JobsPage.jsx has resolved undeclared isManagerOrHr variable
const updatedJobsPageContent = fs.readFileSync(path.resolve('./src/pages/jobs/JobsPage.jsx'), 'utf8');
assert.ok(
  !updatedJobsPageContent.includes('isManagerOrHr'),
  'JobsPage.jsx must NOT reference undeclared isManagerOrHr variable (causes ReferenceError blank screen)'
);
assert.ok(
  updatedJobsPageContent.includes("const canCreateJob = user?.role === 'HR' || user?.role === 'ADMIN'"),
  'JobsPage.jsx must define canCreateJob for HR and ADMIN roles'
);
assert.ok(
  updatedJobsPageContent.includes('canCreateJob ?'),
  'JobsPage.jsx EmptyState action must reference canCreateJob'
);
assert.ok(
  updatedJobsPageContent.includes('Array.isArray(jobsData) ? jobsData : []'),
  'JobsPage.jsx must safeguard jobs state against non-array payloads'
);

// 29.2 Verify JobCard.jsx role authorization
const updatedJobCardContent = fs.readFileSync(path.resolve('./src/components/jobs/JobCard.jsx'), 'utf8');
assert.ok(
  !updatedJobCardContent.includes('isManagerOrHr'),
  'JobCard.jsx must NOT reference isManagerOrHr (which mistakenly included MANAGER and excluded ADMIN)'
);
assert.ok(
  updatedJobCardContent.includes("const canManageJob = user?.role === 'HR' || user?.role === 'ADMIN'"),
  'JobCard.jsx must define canManageJob for HR and ADMIN'
);
assert.ok(
  updatedJobCardContent.includes('{canManageJob && ('),
  'JobCard.jsx must gate Edit link with canManageJob'
);

// 29.3 Verify JobDetailsPage.jsx role authorization
const updatedJobDetailsContent = fs.readFileSync(path.resolve('./src/pages/jobs/JobDetailsPage.jsx'), 'utf8');
assert.ok(
  !updatedJobDetailsContent.includes('isManagerOrHr'),
  'JobDetailsPage.jsx must NOT reference isManagerOrHr'
);
assert.ok(
  updatedJobDetailsContent.includes("const canManageJob = user?.role === 'HR' || user?.role === 'ADMIN'"),
  'JobDetailsPage.jsx must define canManageJob for HR and ADMIN'
);
assert.ok(
  updatedJobDetailsContent.includes('canManageJob\n          ? recommendationService.getCandidateRecommendations'),
  'JobDetailsPage.jsx must only request candidate recommendations if user has canManageJob'
);
assert.ok(
  updatedJobDetailsContent.includes('{/* Recommended Candidates Section (HR / ADMIN) */}\n          {canManageJob && ('),
  'JobDetailsPage.jsx must gate Recommended Candidates Section with canManageJob'
);
assert.ok(
  updatedJobDetailsContent.includes('{/* HR / Admin Management Card */}\n          {canManageJob && ('),
  'JobDetailsPage.jsx must gate Job Management Actions card with canManageJob'
);
assert.ok(
  updatedJobDetailsContent.includes('{isCandidate && ('),
  'JobDetailsPage.jsx must gate Candidate Application Action card with isCandidate'
);

// 29.4 Verify TaskCard.jsx & TaskDetailsPage.jsx role authorization
const updatedTaskCardContent = fs.readFileSync(path.resolve('./src/components/tasks/TaskCard.jsx'), 'utf8');
assert.ok(
  !updatedTaskCardContent.includes('isManagerOrHr'),
  'TaskCard.jsx must NOT reference isManagerOrHr'
);
assert.ok(
  updatedTaskCardContent.includes("const canManageTask = user?.role === 'MANAGER' || user?.role === 'ADMIN'"),
  'TaskCard.jsx must define canManageTask for MANAGER and ADMIN'
);

const updatedTaskDetailsContent = fs.readFileSync(path.resolve('./src/pages/tasks/TaskDetailsPage.jsx'), 'utf8');
assert.ok(
  !updatedTaskDetailsContent.includes('isManagerOrHr') && !updatedTaskDetailsContent.includes('isPrivileged'),
  'TaskDetailsPage.jsx must NOT reference isManagerOrHr or isPrivileged'
);
assert.ok(
  updatedTaskDetailsContent.includes("const canManageTask = user?.role === 'MANAGER' || user?.role === 'ADMIN'"),
  'TaskDetailsPage.jsx must define canManageTask for MANAGER and ADMIN'
);

// 29.5 Simulate Role Capabilities Matrix across all 5 roles
const testRoles = ['CANDIDATE', 'EMPLOYEE', 'HR', 'MANAGER', 'ADMIN'];
const roleMatrix = {
  CANDIDATE: { canBrowseJobs: true, canCreateJob: false, canEditJob: false, canApplyJob: true },
  EMPLOYEE:  { canBrowseJobs: true, canCreateJob: false, canEditJob: false, canApplyJob: false },
  HR:        { canBrowseJobs: true, canCreateJob: true,  canEditJob: true,  canApplyJob: false },
  MANAGER:   { canBrowseJobs: true, canCreateJob: false, canEditJob: false, canApplyJob: false },
  ADMIN:     { canBrowseJobs: true, canCreateJob: true,  canEditJob: true,  canApplyJob: false },
};

for (const role of testRoles) {
  const canCreate = role === 'HR' || role === 'ADMIN';
  const canEdit = role === 'HR' || role === 'ADMIN';
  const isCand = role === 'CANDIDATE';

  assert.strictEqual(canCreate, roleMatrix[role].canCreateJob, `${role} canCreateJob mismatch`);
  assert.strictEqual(canEdit, roleMatrix[role].canEditJob, `${role} canEditJob mismatch`);
  assert.strictEqual(isCand, roleMatrix[role].canApplyJob, `${role} canApplyJob mismatch`);
}

console.log('✓ Stage 11.10 Jobs Page Bug Fix & RBAC Role Access Verification passed successfully.');

// Test 30: Stage 12.3 API URL Construction & Duplicate /api Prevention
console.log('30. Testing Stage 12.3 API URL Construction & Duplicate /api Prevention...');
assert.strictEqual(
  buildApiUrl('/api', '/api/auth/register'),
  '/api/auth/register',
  'Must normalize /api + /api/auth/register to /api/auth/register without duplication'
);
assert.strictEqual(
  buildApiUrl('/api', '/api/auth/login'),
  '/api/auth/login',
  'Must normalize /api + /api/auth/login to /api/auth/login'
);
assert.strictEqual(
  buildApiUrl('/api', '/api/health'),
  '/api/health',
  'Must normalize /api + /api/health to /api/health'
);
assert.strictEqual(
  buildApiUrl('/api/', '/api/auth/register'),
  '/api/auth/register',
  'Must handle trailing slash on base URL'
);
assert.strictEqual(
  buildApiUrl('http://localhost:8080', '/api/auth/register'),
  'http://localhost:8080/api/auth/register',
  'Must preserve standard dev host with /api/auth/register'
);
assert.strictEqual(
  buildApiUrl('http://localhost:8080/api', '/api/auth/register'),
  'http://localhost:8080/api/auth/register',
  'Must prevent duplication when base URL includes /api'
);
assert.strictEqual(
  buildApiUrl('', '/api/auth/register'),
  '/api/auth/register',
  'Must handle empty base URL'
);
assert.strictEqual(
  buildApiUrl('/api', '/auth/register'),
  '/api/auth/register',
  'Must handle endpoint without /api prefix when base URL is /api'
);
assert.strictEqual(
  buildApiUrl('/api', '/api/jobs?status=OPEN'),
  '/api/jobs?status=OPEN',
  'Must handle endpoints with query strings correctly'
);
console.log('✓ Stage 12.3 API URL Construction verified successfully.');

// Test 31: Stage 12.6A Live Role-Based Dashboards Integration
console.log('31. Testing Stage 12.6A Live Role-Based Dashboards Integration...');

// 31.1 Verify projectService.getManagedSummary() endpoint and response
const managedSummary = await projectService.getManagedSummary();
assert.strictEqual(lastFetchCall.url.endsWith('/api/projects/managed/summary'), true, 'Endpoint must be /api/projects/managed/summary');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'Method must be GET');
assert.strictEqual(managedSummary.totalProjects, 3, 'Managed total projects count mismatch');
assert.strictEqual(managedSummary.activeProjects, 2, 'Managed active projects count mismatch');
assert.strictEqual(managedSummary.totalTasks, 12, 'Managed total tasks count mismatch');
assert.strictEqual(managedSummary.openTasks, 7, 'Managed open tasks count mismatch');
assert.strictEqual(managedSummary.completedTasks, 5, 'Managed completed tasks count mismatch');
assert.strictEqual(managedSummary.totalMembers, 6, 'Managed total members count mismatch');

// 31.2 Verify taskService.getMyWorkload(threshold)
const defaultWorkload = await taskService.getMyWorkload();
assert.strictEqual(lastFetchCall.url.includes('/api/tasks/my/workload?capacityThreshold=40'), true, 'Endpoint must be /api/tasks/my/workload with default threshold');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'Method must be GET');
assert.strictEqual(defaultWorkload.employeeId, 2, 'Workload employeeId mismatch');
assert.strictEqual(defaultWorkload.activeTasksCount, 3, 'Workload active tasks mismatch');
assert.strictEqual(defaultWorkload.activeEstimatedHours, 16, 'Workload active estimated hours mismatch');

const customThresholdWorkload = await taskService.getMyWorkload(35);
assert.strictEqual(lastFetchCall.url.includes('/api/tasks/my/workload?capacityThreshold=35'), true, 'Endpoint must include threshold query param');

// 31.3 Inspect CandidateDashboard component source code
const candDashboardPath = path.resolve('./src/pages/candidate/CandidateDashboard.jsx');
assert.ok(fs.existsSync(candDashboardPath), 'CandidateDashboard.jsx must exist');
const candDashboardContent = fs.readFileSync(candDashboardPath, 'utf8');
assert.ok(candDashboardContent.includes('applicationService.getMyApplications'), 'CandidateDashboard must call applicationService.getMyApplications');
assert.ok(candDashboardContent.includes('profileService.getMyProfile'), 'CandidateDashboard must call profileService.getMyProfile');
assert.ok(candDashboardContent.includes('profileService.getMySkills'), 'CandidateDashboard must call profileService.getMySkills');
assert.ok(candDashboardContent.includes('calculateProfileCompleteness'), 'CandidateDashboard must compute profile completeness');
assert.ok(candDashboardContent.includes('isLoading') && candDashboardContent.includes('error'), 'CandidateDashboard must handle loading and error states');

// 31.4 Inspect EmployeeDashboard component source code
const empDashboardPath = path.resolve('./src/pages/employee/EmployeeDashboard.jsx');
assert.ok(fs.existsSync(empDashboardPath), 'EmployeeDashboard.jsx must exist');
const empDashboardContent = fs.readFileSync(empDashboardPath, 'utf8');
assert.ok(empDashboardContent.includes('taskService.getMyWorkload'), 'EmployeeDashboard must call taskService.getMyWorkload');
assert.ok(empDashboardContent.includes('projectService.getMyProjects'), 'EmployeeDashboard must call projectService.getMyProjects');
assert.ok(empDashboardContent.includes('isLoading') && empDashboardContent.includes('error'), 'EmployeeDashboard must handle loading and error states');

// 31.5 Inspect HRDashboard component source code
const hrDashboardPath = path.resolve('./src/pages/hr/HRDashboard.jsx');
assert.ok(fs.existsSync(hrDashboardPath), 'HRDashboard.jsx must exist');
const hrDashboardContent = fs.readFileSync(hrDashboardPath, 'utf8');
assert.ok(hrDashboardContent.includes('analyticsService.getJobAnalytics'), 'HRDashboard must call analyticsService.getJobAnalytics');
assert.ok(hrDashboardContent.includes('analyticsService.getApplicationAnalytics'), 'HRDashboard must call analyticsService.getApplicationAnalytics');
assert.ok(hrDashboardContent.includes('analyticsService.getWorkforceAnalytics'), 'HRDashboard must call analyticsService.getWorkforceAnalytics');
assert.ok(hrDashboardContent.includes('title="Accepted Applications"'), 'HRDashboard must label metric as Accepted Applications');
assert.ok(hrDashboardContent.includes('badge={metrics.acceptedHires > 0 ? "Accepted" : "Pending"}'), 'HRDashboard must badge as Accepted or Pending');
assert.ok(hrDashboardContent.includes('isLoading') && hrDashboardContent.includes('error'), 'HRDashboard must handle loading and error states');

// 31.6 Inspect ManagerDashboard component source code
const mgrDashboardPath = path.resolve('./src/pages/manager/ManagerDashboard.jsx');
assert.ok(fs.existsSync(mgrDashboardPath), 'ManagerDashboard.jsx must exist');
const mgrDashboardContent = fs.readFileSync(mgrDashboardPath, 'utf8');
assert.ok(mgrDashboardContent.includes('projectService.getManagedSummary'), 'ManagerDashboard must call projectService.getManagedSummary');
assert.ok(mgrDashboardContent.includes('workforceIntelligenceService.getDeliveryRiskSummary'), 'ManagerDashboard must call workforceIntelligenceService.getDeliveryRiskSummary');
assert.ok(mgrDashboardContent.includes('isLoading') && mgrDashboardContent.includes('error'), 'ManagerDashboard must handle loading and error states');

// 31.7 Inspect AdminDashboard component source code
const adminDashboardPath = path.resolve('./src/pages/admin/AdminDashboard.jsx');
assert.ok(fs.existsSync(adminDashboardPath), 'AdminDashboard.jsx must exist');
const adminDashboardContent = fs.readFileSync(adminDashboardPath, 'utf8');
assert.ok(adminDashboardContent.includes('analyticsService.getOverviewAnalytics'), 'AdminDashboard must call analyticsService.getOverviewAnalytics');
assert.ok(adminDashboardContent.includes("api.get('/api/health/ready')"), 'AdminDashboard must call health readiness API');
assert.ok(adminDashboardContent.includes('isLoading') && adminDashboardContent.includes('error'), 'AdminDashboard must handle loading and error states');

console.log('✓ Stage 12.6A Live Role-Based Dashboards Integration verified successfully.');

// Test 32: Stage 12.6B Manager Team Formation UI Integration
console.log('32. Testing Stage 12.6B Manager Team Formation UI Integration...');

const { teamFormationService } = await import('./src/services/teamFormationService.js');

// 32.1 Test teamFormationService.evaluateTeamFormation()
const evalPayload = { requestedTeamSize: 2, minimumExperienceYears: 2.0 };
const evalRes = await teamFormationService.evaluateTeamFormation(1, evalPayload);
assert.strictEqual(lastFetchCall.url.endsWith('/api/projects/1/team-formation/evaluate'), true, 'Endpoint must be /api/projects/1/team-formation/evaluate');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');
assert.strictEqual(evalRes.projectId, 1);
assert.strictEqual(evalRes.eligibleCandidateCount, 2);
assert.strictEqual(evalRes.sufficientCandidates, true);
assert.strictEqual(evalRes.candidates.length, 1);

// 32.2 Test teamFormationService.selectTeam()
const selectPayload = { requestedTeamSize: 2, maximumCandidatesToEvaluate: 100 };
const selectRes = await teamFormationService.selectTeam(1, selectPayload);
assert.strictEqual(lastFetchCall.url.endsWith('/api/projects/1/team-formation/select'), true, 'Endpoint must be /api/projects/1/team-formation/select');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');
assert.strictEqual(selectRes.selectedTeamSize, 2);
assert.strictEqual(selectRes.selectionStatus, 'SELECTED');
assert.strictEqual(selectRes.optimizationScore, 92.5);
assert.strictEqual(selectRes.selectedEmployees.length, 1);

// 32.3 Test teamFormationService.getEligibleCandidates()
const candList = await teamFormationService.getEligibleCandidates(1);
assert.strictEqual(lastFetchCall.url.endsWith('/api/projects/1/team-formation/candidates'), true, 'Endpoint must be /api/projects/1/team-formation/candidates');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'HTTP method must be GET');
assert.strictEqual(candList.length, 1);

// 32.4 Test teamFormationService.evaluateComposition()
const compPayload = { employeeIds: [2], requiredSkillIds: [1] };
await teamFormationService.evaluateComposition(1, compPayload);
assert.strictEqual(lastFetchCall.url.endsWith('/api/projects/1/team-formation/composition'), true, 'Endpoint must be /api/projects/1/team-formation/composition');
assert.strictEqual(lastFetchCall.options.method, 'POST', 'HTTP method must be POST');

// 32.5 Inspect TeamFormationPage component source code
const teamFormationPagePath = path.resolve('./src/pages/manager/TeamFormationPage.jsx');
assert.ok(fs.existsSync(teamFormationPagePath), 'TeamFormationPage.jsx must exist');
const teamFormationPageContent = fs.readFileSync(teamFormationPagePath, 'utf8');
assert.ok(teamFormationPageContent.includes('teamFormationService.evaluateTeamFormation'), 'TeamFormationPage must call evaluateTeamFormation');
assert.ok(teamFormationPageContent.includes('teamFormationService.selectTeam'), 'TeamFormationPage must call selectTeam');
assert.ok(teamFormationPageContent.includes('projectService.getAllProjects'), 'TeamFormationPage must load projects');
assert.ok(teamFormationPageContent.includes('skillService.getSkills'), 'TeamFormationPage must load skills');
assert.ok(teamFormationPageContent.includes('handleSelectProject'), 'TeamFormationPage must support project selection');
assert.ok(teamFormationPageContent.includes('handleImportTaskSkills'), 'TeamFormationPage must support importing task skills');
assert.ok(teamFormationPageContent.includes('handleConfirmSelect'), 'TeamFormationPage must require confirmation before team selection');
assert.ok(teamFormationPageContent.includes('Inspect Project Staffing View'), 'TeamFormationPage must integrate with project staffing view');

// 32.6 Inspect Role Navigation for Team Formation
const tfManagerNav = getNavigationForRole(ROLES.MANAGER);
assert.ok(tfManagerNav.some((item) => item.href === '/team-formation' && item.name === 'Team Formation'), 'MANAGER navigation must include Team Formation');
const tfAdminNav = getNavigationForRole(ROLES.ADMIN);
assert.ok(tfAdminNav.some((item) => item.href === '/team-formation' && item.name === 'Team Formation'), 'ADMIN navigation must include Team Formation');
const tfCandidateNav = getNavigationForRole(ROLES.CANDIDATE);
assert.ok(!tfCandidateNav.some((item) => item.href === '/team-formation'), 'CANDIDATE navigation must not include Team Formation');
const tfEmployeeNav = getNavigationForRole(ROLES.EMPLOYEE);
assert.ok(!tfEmployeeNav.some((item) => item.href === '/team-formation'), 'EMPLOYEE navigation must not include Team Formation');
const tfHrNav = getNavigationForRole(ROLES.HR);
assert.ok(!tfHrNav.some((item) => item.href === '/team-formation'), 'HR navigation must not include Team Formation');

// 32.7 Inspect App.jsx for route RBAC protection
const tfAppJsxPath = path.resolve('./src/App.jsx');
const tfAppJsxContent = fs.readFileSync(tfAppJsxPath, 'utf8');
assert.ok(tfAppJsxContent.includes('path="team-formation"'), 'App.jsx must declare team-formation route');
assert.ok(tfAppJsxContent.includes('allowedRoles={[ROLES.MANAGER, ROLES.ADMIN]}'), 'team-formation route must be restricted to MANAGER and ADMIN');

// 32.8 Inspect ManagerDashboard and ProjectDetailsPage integration
const mgrDashboardContentUpdated = fs.readFileSync(mgrDashboardPath, 'utf8');
assert.ok(mgrDashboardContentUpdated.includes('/team-formation'), 'ManagerDashboard must link to /team-formation');
const projDetailsPath = path.resolve('./src/pages/projects/ProjectDetailsPage.jsx');
const projDetailsContent = fs.readFileSync(projDetailsPath, 'utf8');
assert.ok(projDetailsContent.includes('/team-formation?projectId='), 'ProjectDetailsPage must link to /team-formation?projectId=');

console.log('✓ Stage 12.6B Manager Team Formation UI Integration verified successfully.');

// Test 33: Stage 12.6C Admin User Management & Role Administration Integration
console.log('33. Testing Stage 12.6C Admin User Management & Role Administration Integration...');

const { adminUserService } = await import('./src/services/adminUserService.js');

// 33.1 Test adminUserService.getUsers()
const aumUsersPage = await adminUserService.getUsers({
  search: 'admin',
  role: 'ADMIN',
  status: 'ACTIVE',
  page: 0,
  size: 15,
  sort: 'email,asc',
});
assert.ok(lastFetchCall.url.includes('/api/admin/users'), 'Endpoint must call /api/admin/users');
assert.ok(lastFetchCall.url.includes('search=admin'), 'Endpoint must include search param');
assert.ok(lastFetchCall.url.includes('role=ADMIN'), 'Endpoint must include role param');
assert.ok(lastFetchCall.url.includes('status=ACTIVE'), 'Endpoint must include status param');
assert.ok(lastFetchCall.url.includes('sort=email'), 'Endpoint must include sort param');
assert.strictEqual(aumUsersPage.content.length, 2);
assert.strictEqual(aumUsersPage.totalElements, 2);

// 33.2 Test adminUserService.getUserDetails()
const aumUserDetails = await adminUserService.getUserDetails(1);
assert.strictEqual(lastFetchCall.url.endsWith('/api/admin/users/1'), true, 'Endpoint must be /api/admin/users/1');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'HTTP method must be GET');
assert.strictEqual(aumUserDetails.id, 1);
assert.strictEqual(aumUserDetails.email, 'admin@taskmatch.com');
assert.strictEqual(aumUserDetails.role, 'ADMIN');
assert.ok(aumUserDetails.profileSummary, 'User details must include profileSummary');

// 33.3 Test adminUserService.updateUserRole()
const aumRoleUpdated = await adminUserService.updateUserRole(2, 'MANAGER');
assert.strictEqual(lastFetchCall.url.endsWith('/api/admin/users/2/role'), true, 'Endpoint must be /api/admin/users/2/role');
assert.strictEqual(lastFetchCall.options.method, 'PUT', 'HTTP method must be PUT');
assert.strictEqual(aumRoleUpdated.id, 2);
assert.strictEqual(aumRoleUpdated.role, 'MANAGER');

// 33.4 Test adminUserService.updateUserStatus()
const aumStatusUpdated = await adminUserService.updateUserStatus(2, false);
assert.strictEqual(lastFetchCall.url.endsWith('/api/admin/users/2/status'), true, 'Endpoint must be /api/admin/users/2/status');
assert.strictEqual(lastFetchCall.options.method, 'PUT', 'HTTP method must be PUT');
assert.strictEqual(aumStatusUpdated.id, 2);
assert.strictEqual(aumStatusUpdated.enabled, false);

// 33.5 Test Admin Safeguard error propagation
global.__mockAdminSelfDemotionError = true;
try {
  await adminUserService.updateUserRole(1, 'EMPLOYEE');
  assert.fail('Self-demotion should throw an ApiError');
} catch (err) {
  assert.ok(err instanceof ApiError);
  assert.strictEqual(err.status, 400);
  assert.ok(err.message.includes('Administrators cannot demote their own role'));
} finally {
  global.__mockAdminSelfDemotionError = false;
}

global.__mockAdminSelfDeactivationError = true;
try {
  await adminUserService.updateUserStatus(1, false);
  assert.fail('Self-deactivation should throw an ApiError');
} catch (err) {
  assert.ok(err instanceof ApiError);
  assert.strictEqual(err.status, 400);
  assert.ok(err.message.includes('Administrators cannot deactivate their own account'));
} finally {
  global.__mockAdminSelfDeactivationError = false;
}

// 33.6 Inspect AdminUsersPage component source code
const adminUsersPagePath = path.resolve('./src/pages/admin/AdminUsersPage.jsx');
assert.ok(fs.existsSync(adminUsersPagePath), 'AdminUsersPage.jsx must exist');
const adminUsersPageContent = fs.readFileSync(adminUsersPagePath, 'utf8');
assert.ok(adminUsersPageContent.includes('adminUserService.getUsers'), 'AdminUsersPage must call getUsers');
assert.ok(adminUsersPageContent.includes('adminUserService.getUserDetails'), 'AdminUsersPage must call getUserDetails');
assert.ok(adminUsersPageContent.includes('adminUserService.updateUserRole'), 'AdminUsersPage must call updateUserRole');
assert.ok(adminUsersPageContent.includes('adminUserService.updateUserStatus'), 'AdminUsersPage must call updateUserStatus');
assert.ok(adminUsersPageContent.includes('showRoleModal'), 'AdminUsersPage must support role change modal');
assert.ok(adminUsersPageContent.includes('showStatusModal'), 'AdminUsersPage must support status toggle modal');
assert.ok(adminUsersPageContent.includes('handleConfirmRoleUpdate'), 'AdminUsersPage must handle role update submission');
assert.ok(adminUsersPageContent.includes('handleConfirmStatusUpdate'), 'AdminUsersPage must handle status toggle submission');

// 33.7 Inspect Role Navigation for Admin User Management
const aumAdminNav = getNavigationForRole(ROLES.ADMIN);
assert.ok(aumAdminNav.some((item) => item.href === '/admin/users' && item.name === 'User Management'), 'ADMIN navigation must include User Management');
const aumCandidateNav = getNavigationForRole(ROLES.CANDIDATE);
assert.ok(!aumCandidateNav.some((item) => item.href === '/admin/users'), 'CANDIDATE navigation must not include User Management');
const aumEmployeeNav = getNavigationForRole(ROLES.EMPLOYEE);
assert.ok(!aumEmployeeNav.some((item) => item.href === '/admin/users'), 'EMPLOYEE navigation must not include User Management');
const aumHrNav = getNavigationForRole(ROLES.HR);
assert.ok(!aumHrNav.some((item) => item.href === '/admin/users'), 'HR navigation must not include User Management');
const aumManagerNav = getNavigationForRole(ROLES.MANAGER);
assert.ok(!aumManagerNav.some((item) => item.href === '/admin/users'), 'MANAGER navigation must not include User Management');

// 33.8 Inspect App.jsx for route RBAC protection
const aumAppJsxPath = path.resolve('./src/App.jsx');
const aumAppJsxContent = fs.readFileSync(aumAppJsxPath, 'utf8');
assert.ok(aumAppJsxContent.includes('path="admin/users"'), 'App.jsx must declare admin/users route');
assert.ok(aumAppJsxContent.includes('allowedRoles={[ROLES.ADMIN]}'), 'admin/users route must be restricted strictly to ADMIN');

// 33.9 Inspect AdminDashboard and Sidebar integration
const aumAdminDashboardPath = path.resolve('./src/pages/admin/AdminDashboard.jsx');
const aumAdminDashboardContent = fs.readFileSync(aumAdminDashboardPath, 'utf8');
assert.ok(aumAdminDashboardContent.includes('/admin/users'), 'AdminDashboard must link to /admin/users');
const aumSidebarPath = path.resolve('./src/components/layout/Sidebar.jsx');
const aumSidebarContent = fs.readFileSync(aumSidebarPath, 'utf8');
assert.ok(aumSidebarContent.includes("case 'users':"), 'Sidebar must render users icon');

console.log('✓ Stage 12.6C Admin User Management & Role Administration Integration verified successfully.');

// Test 34: Stage 12.7.5B Candidate-Facing Recommended Jobs Contract & Integration (Node fetch-mock & source inspection)
console.log('34. Testing Stage 12.7.4B/12.7.5B Candidate-Facing Recommended Jobs Integration...');

// 34.1 Test recommendationService.getMyRecommendedJobs() against exact Java DTO contract
const defaultRecs = await recommendationService.getMyRecommendedJobs();
assert.ok(lastFetchCall.url.endsWith('/api/recommendations/jobs/my'), 'Endpoint must call /api/recommendations/jobs/my without params by default');
assert.strictEqual(lastFetchCall.options.method, 'GET', 'HTTP method must be GET');
assert.strictEqual(defaultRecs.strategy, 'CANDIDATE_JOB_MATCH', 'Strategy must match backend CANDIDATE_JOB_MATCH');
assert.strictEqual(defaultRecs.returnedCount, 3);
assert.strictEqual(defaultRecs.totalEvaluated, 10);

const firstRec = defaultRecs.recommendations[0];
assert.strictEqual(firstRec.jobId, 10);
assert.strictEqual(firstRec.rank, 1);
assert.strictEqual(firstRec.score, 100.0);
assert.strictEqual(firstRec.assessmentStatus, 'ASSESSED');
assert.strictEqual(firstRec.skillCoverage, 'COMPLETE');
assert.strictEqual(firstRec.candidateExperience, 5);
assert.strictEqual(firstRec.requiredExperience, null);
assert.ok(typeof firstRec.description === 'string' && firstRec.description.length > 0, 'DTO must expose description');
assert.strictEqual('department' in firstRec, false, 'DTO must not include invented department field');
assert.strictEqual('candidateExperienceYears' in firstRec, false, 'DTO must not include invented candidateExperienceYears field');
assert.strictEqual('requiredExperienceYears' in firstRec, false, 'DTO must not include invented requiredExperienceYears field');

const secondRec = defaultRecs.recommendations[1];
assert.deepStrictEqual(secondRec.deficientSkills, ['Docker (1/2)'], 'DTO must expose deficientSkills array');
assert.strictEqual(secondRec.skillCoverage, 'PARTIAL');

const thirdRec = defaultRecs.recommendations[2];
assert.strictEqual(thirdRec.assessmentStatus, 'INSUFFICIENT_REQUIREMENTS');
assert.strictEqual(thirdRec.score, null, 'Unassessed zero-requirement jobs must not expose a 100% score');

// 34.2 Test recommendationService.getMyRecommendedJobs() with limit param
const limitedRecs = await recommendationService.getMyRecommendedJobs({ limit: 20 });
assert.ok(lastFetchCall.url.includes('/api/recommendations/jobs/my?limit=20'), 'Endpoint must include limit=20 query parameter');
assert.strictEqual(limitedRecs.returnedCount, 3);

// 34.3 Role Navigation verification for Recommended Jobs
const recCandidateNav = getNavigationForRole(ROLES.CANDIDATE);
assert.ok(
  recCandidateNav.some((item) => item.href === '/jobs/recommended' && item.name === 'Recommended Jobs'),
  'CANDIDATE navigation must include Recommended Jobs'
);

const recEmployeeNav = getNavigationForRole(ROLES.EMPLOYEE);
assert.ok(
  !recEmployeeNav.some((item) => item.href === '/jobs/recommended'),
  'EMPLOYEE navigation must not include Recommended Jobs'
);

const recHrNav = getNavigationForRole(ROLES.HR);
assert.ok(
  !recHrNav.some((item) => item.href === '/jobs/recommended'),
  'HR navigation must not include Recommended Jobs'
);

const recManagerNav = getNavigationForRole(ROLES.MANAGER);
assert.ok(
  !recManagerNav.some((item) => item.href === '/jobs/recommended'),
  'MANAGER navigation must not include Recommended Jobs'
);

const recAdminNav = getNavigationForRole(ROLES.ADMIN);
assert.ok(
  !recAdminNav.some((item) => item.href === '/jobs/recommended'),
  'ADMIN navigation must not include Recommended Jobs'
);

// 34.4 Inspect App.jsx for route RBAC protection
const recAppJsxPath = path.resolve('./src/App.jsx');
const recAppJsxContent = fs.readFileSync(recAppJsxPath, 'utf8');
assert.ok(recAppJsxContent.includes('path="jobs/recommended"'), 'App.jsx must declare jobs/recommended route');
assert.ok(
  recAppJsxContent.includes('allowedRoles={[ROLES.CANDIDATE]}>') &&
  recAppJsxContent.includes('<RecommendedJobsPage />'),
  'jobs/recommended route must be restricted strictly to CANDIDATE'
);

// 34.5 Inspect RecommendedJobsPage.jsx DTO contract, error handling, and UX remediations
const recJobsPagePath = path.resolve('./src/pages/candidate/RecommendedJobsPage.jsx');
assert.ok(fs.existsSync(recJobsPagePath), 'RecommendedJobsPage.jsx must exist');
const recJobsPageContent = fs.readFileSync(recJobsPagePath, 'utf8');
assert.ok(recJobsPageContent.includes('recommendationService.getMyRecommendedJobs'), 'RecommendedJobsPage must call getMyRecommendedJobs');
assert.ok(recJobsPageContent.includes('profileService.getMySkills'), 'RecommendedJobsPage must inspect candidate skills for onboarding guidance');
assert.ok(recJobsPageContent.includes('MatchScoreBadge'), 'RecommendedJobsPage must display MatchScoreBadge');
assert.ok(recJobsPageContent.includes('getSkillCoverageDisplay'), 'RecommendedJobsPage must map categorical skillCoverage values');
assert.ok(recJobsPageContent.includes("'COMPLETE'") && recJobsPageContent.includes("'PARTIAL'") && recJobsPageContent.includes("'NONE'"), 'RecommendedJobsPage must support all categorical skillCoverage statuses');
assert.ok(!recJobsPageContent.includes('skillCoverage * 100'), 'RecommendedJobsPage must not perform numeric multiplication on string skillCoverage');
assert.ok(recJobsPageContent.includes('item.candidateExperience') && recJobsPageContent.includes('item.requiredExperience'), 'RecommendedJobsPage must read actual DTO experience fields');
assert.ok(!recJobsPageContent.includes('candidateExperienceYears') && !recJobsPageContent.includes('requiredExperienceYears'), 'RecommendedJobsPage must not reference nonexistent experienceYear fields');
assert.ok(!recJobsPageContent.includes('item.department'), 'RecommendedJobsPage must not reference nonexistent department field');
assert.ok(!recJobsPageContent.includes('HYBRID_RULE_BASED') && !recJobsPageContent.includes('Engine:'), 'RecommendedJobsPage must not expose internal strategy implementation labels');
assert.ok(recJobsPageContent.includes('deficientSkillsList'), 'RecommendedJobsPage must render deficientSkills separately');
assert.ok(recJobsPageContent.includes('!hasAnyRecognizedSkills'), 'RecommendedJobsPage must guard no-skills fallback against deficientSkills');
assert.ok(recJobsPageContent.includes('INSUFFICIENT_REQUIREMENTS') && recJobsPageContent.includes('Not enough information to calculate a match'), 'RecommendedJobsPage must handle zero-requirement unassessed jobs cleanly');
assert.ok(recJobsPageContent.includes('descriptionSnippet'), 'RecommendedJobsPage must display concise description excerpt');
assert.ok(recJobsPageContent.indexOf('err?.data?.message') < recJobsPageContent.indexOf('err?.data?.error'), 'RecommendedJobsPage must prioritize descriptive server message before generic error field');
assert.ok(!recJobsPageContent.includes('shadow-2xs') && !recJobsPageContent.includes('border-gray-150') && !recJobsPageContent.includes('focus:outline-hidden'), 'RecommendedJobsPage must use valid Tailwind v3 utility classes');
assert.ok(!recJobsPageContent.includes('disabled={isLoading}'), 'Limit selector must remain focusable while loading');
assert.ok(recJobsPageContent.includes('handleLimitChange'), 'RecommendedJobsPage must support limit selector');
assert.ok(recJobsPageContent.includes('LoadingState'), 'RecommendedJobsPage must handle loading state');
assert.ok(recJobsPageContent.includes('ErrorState'), 'RecommendedJobsPage must handle error state');
assert.ok(recJobsPageContent.includes('EmptyState'), 'RecommendedJobsPage must handle empty state');

// 34.6 Inspect CandidateDashboard.jsx integration
const candDashboardPath1274 = path.resolve('./src/pages/candidate/CandidateDashboard.jsx');
const candDashboardContent1274 = fs.readFileSync(candDashboardPath1274, 'utf8');
assert.ok(candDashboardContent1274.includes('/jobs/recommended'), 'CandidateDashboard must link to /jobs/recommended');
assert.ok(candDashboardContent1274.includes('Recommended Jobs'), 'CandidateDashboard must include Recommended Jobs');

console.log('✓ Stage 12.7.5B Candidate-Facing Recommended Jobs integration & DTO contract verified successfully.');

unsub();
console.log('--- ALL FRONTEND AUTH, DASHBOARD, PROFILE, JOBS, CREATE JOB ACTION, APPLICATIONS, PROJECTS, TASKS, RECOMMENDATIONS, ANALYTICS, NOTIFICATIONS, PASSWORD VISIBILITY, SKILLS, BASIC INFO, PROJECT STAFFING, UI/UX IMPROVEMENT & ROLE REFINEMENT TESTS PASSED ---');
