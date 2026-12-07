export const E2E_BASE_URL = process.env.PLAYWRIGHT_BASE_URL || 'http://127.0.0.1:18081';
export const E2E_API_BASE = `${E2E_BASE_URL}/api`;
export const E2E_BACKEND_CONTAINER = 'taskmatch-e2e-backend';
export const E2E_POSTGRES_CONTAINER = 'taskmatch-e2e-postgres';
export const E2E_DB_NAME = 'taskmatch_e2e';
export const E2E_DB_USER = 'e2e_user';

export const E2E_PASSWORD = process.env.E2E_TEST_PASSWORD || 'TaskMatchE2E#2026';

export const E2E_ACCOUNTS = Object.freeze({
  candidate: {
    email: 'e2e.candidate.seeded@taskmatch.test',
    role: 'CANDIDATE',
    password: E2E_PASSWORD,
  },
  employee: {
    email: 'e2e.employee@taskmatch.test',
    role: 'EMPLOYEE',
    password: E2E_PASSWORD,
  },
  hr: {
    email: 'e2e.hr@taskmatch.test',
    role: 'HR',
    password: E2E_PASSWORD,
  },
  manager1: {
    email: 'e2e.manager1@taskmatch.test',
    role: 'MANAGER',
    password: E2E_PASSWORD,
  },
  manager2: {
    email: 'e2e.manager2@taskmatch.test',
    role: 'MANAGER',
    password: E2E_PASSWORD,
  },
  admin: {
    email: 'e2e.admin@taskmatch.test',
    role: 'ADMIN',
    password: E2E_PASSWORD,
  },
  target: {
    email: 'e2e.target@taskmatch.test',
    role: 'CANDIDATE',
    password: E2E_PASSWORD,
  },
  disabled: {
    email: 'e2e.disabled@taskmatch.test',
    role: 'CANDIDATE',
    password: E2E_PASSWORD,
  },
});
