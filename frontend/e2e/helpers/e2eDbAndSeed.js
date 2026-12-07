import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import {
  E2E_ACCOUNTS,
  E2E_API_BASE,
  E2E_BACKEND_CONTAINER,
  E2E_DB_NAME,
  E2E_DB_USER,
  E2E_POSTGRES_CONTAINER,
} from './e2eConstants.js';

export const E2E_STATE_FILE = path.resolve(process.cwd(), 'e2e/.e2e-state.json');

function runPsql(sql) {
  return execFileSync(
    'docker',
    ['exec', '-i', E2E_POSTGRES_CONTAINER, 'psql', '-U', E2E_DB_USER, '-d', E2E_DB_NAME, '-v', 'ON_ERROR_STOP=1', '-tAc', sql],
    { encoding: 'utf8' }
  ).trim();
}

export async function verifyE2eIsolation() {
  // 1. Verify health readiness through Nginx -> backend -> disposable postgres
  const healthRes = await fetch(`${E2E_API_BASE}/health/ready`);
  if (!healthRes.ok) {
    throw new Error(`E2E stack health check failed with status ${healthRes.status}`);
  }
  const healthJson = await healthRes.json();
  if (healthJson?.status !== 'UP' || healthJson?.components?.database !== 'UP') {
    throw new Error(`Unexpected health readiness payload: ${JSON.stringify(healthJson)}`);
  }

  // 2. Verify backend container points ONLY to taskmatch_e2e and NOT persistent volume/network
  const backendInspect = execFileSync(
    'docker',
    ['inspect', E2E_BACKEND_CONTAINER, '--format', '{{json .Config.Env}}||{{json .HostConfig.NetworkMode}}||{{json .Mounts}}'],
    { encoding: 'utf8' }
  );
  if (!backendInspect.includes('jdbc:postgresql://postgres:5432/taskmatch_e2e')) {
    throw new Error('E2E backend is NOT configured for taskmatch_e2e! Aborting.');
  }
  if (backendInspect.includes('taskmatch_postgres_data') || backendInspect.includes('"taskmatch-network"')) {
    throw new Error('E2E backend touches persistent dev volume or network! Aborting.');
  }

  // 3. Verify psql target container connects strictly to taskmatch_e2e database
  const dbName = runPsql('SELECT current_database();');
  if (dbName !== E2E_DB_NAME) {
    throw new Error(`Expected database ${E2E_DB_NAME}, got ${dbName}! Aborting.`);
  }
}

async function apiJson(endpoint, { method = 'GET', token, body } = {}) {
  const headers = { Accept: 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const res = await fetch(`${E2E_API_BASE}${endpoint}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { raw: text };
  }

  return { status: res.status, ok: res.ok, data };
}

async function registerUser(email, password, role) {
  const res = await apiJson('/auth/register', {
    method: 'POST',
    body: { email, password, role },
  });
  if (!res.ok) {
    throw new Error(`Failed to register ${email} (${role}): HTTP ${res.status} ${JSON.stringify(res.data)}`);
  }
  return res.data;
}

async function loginUser(email, password) {
  const res = await apiJson('/auth/login', {
    method: 'POST',
    body: { email, password },
  });
  if (!res.ok || !res.data?.token) {
    throw new Error(`Failed to login ${email}: HTTP ${res.status}`);
  }
  return res.data;
}

export async function resetAndSeedE2eDatabase() {
  await verifyE2eIsolation();

  // Clear domain/user tables ONLY in taskmatch_e2e (preserve skills catalog & flyway history)
  runPsql(`
    TRUNCATE TABLE
      notifications,
      recommendation_history,
      task_assignments,
      task_skills,
      tasks,
      project_memberships,
      projects,
      job_applications,
      jobs,
      user_skills,
      user_profiles,
      users
    RESTART IDENTITY CASCADE;
  `);

  // Verify public registration of ADMIN is blocked cleanly before seeding
  const adminRegAttempt = await apiJson('/auth/register', {
    method: 'POST',
    body: {
      email: E2E_ACCOUNTS.admin.email,
      password: E2E_ACCOUNTS.admin.password,
      role: 'ADMIN',
    },
  });
  if (adminRegAttempt.ok) {
    throw new Error('Security regression: public registration permitted ADMIN role!');
  }

  // Register deterministic accounts via real backend BCrypt encoder
  await registerUser(E2E_ACCOUNTS.candidate.email, E2E_ACCOUNTS.candidate.password, 'CANDIDATE');
  await registerUser(E2E_ACCOUNTS.employee.email, E2E_ACCOUNTS.employee.password, 'EMPLOYEE');
  await registerUser(E2E_ACCOUNTS.hr.email, E2E_ACCOUNTS.hr.password, 'HR');
  await registerUser(E2E_ACCOUNTS.manager1.email, E2E_ACCOUNTS.manager1.password, 'MANAGER');
  await registerUser(E2E_ACCOUNTS.manager2.email, E2E_ACCOUNTS.manager2.password, 'MANAGER');
  await registerUser(E2E_ACCOUNTS.target.email, E2E_ACCOUNTS.target.password, 'CANDIDATE');
  await registerUser(E2E_ACCOUNTS.disabled.email, E2E_ACCOUNTS.disabled.password, 'CANDIDATE');
  // Register admin initially as CANDIDATE then promote strictly in disposable E2E DB
  await registerUser(E2E_ACCOUNTS.admin.email, E2E_ACCOUNTS.admin.password, 'CANDIDATE');

  runPsql(`
    UPDATE users SET role = 'ADMIN' WHERE email = '${E2E_ACCOUNTS.admin.email}';
    UPDATE users SET enabled = FALSE WHERE email = '${E2E_ACCOUNTS.disabled.email}';
  `);

  // Authenticate provisioned roles via real /api/auth/login
  const candAuth = await loginUser(E2E_ACCOUNTS.candidate.email, E2E_ACCOUNTS.candidate.password);
  const empAuth = await loginUser(E2E_ACCOUNTS.employee.email, E2E_ACCOUNTS.employee.password);
  const hrAuth = await loginUser(E2E_ACCOUNTS.hr.email, E2E_ACCOUNTS.hr.password);
  const mgr1Auth = await loginUser(E2E_ACCOUNTS.manager1.email, E2E_ACCOUNTS.manager1.password);
  const mgr2Auth = await loginUser(E2E_ACCOUNTS.manager2.email, E2E_ACCOUNTS.manager2.password);
  const adminAuth = await loginUser(E2E_ACCOUNTS.admin.email, E2E_ACCOUNTS.admin.password);

  // Fetch system skills catalog
  const skillsRes = await apiJson('/skills', { token: empAuth.token });
  const skills = Array.isArray(skillsRes.data) ? skillsRes.data : [];
  const javaSkill = skills.find((s) => s.name === 'Java');
  const springSkill = skills.find((s) => s.name === 'Spring Boot');
  const pgSkill = skills.find((s) => s.name === 'PostgreSQL');
  if (!javaSkill || !springSkill || !pgSkill) {
    throw new Error('Expected system skills Java, Spring Boot, PostgreSQL missing in E2E DB');
  }

  // Seed Candidate & Employee profiles + skills
  await apiJson('/profile', { method: 'POST', token: candAuth.token });
  await apiJson('/profile/basic', {
    method: 'PUT',
    token: candAuth.token,
    body: { firstName: 'Asha', lastName: 'Candidate', phone: '9876543210', location: 'Bengaluru', bio: 'Java engineer' },
  });
  await apiJson('/profile/professional', {
    method: 'PUT',
    token: candAuth.token,
    body: { currentJobTitle: 'Backend Engineer', yearsOfExperience: 4, education: 'B.Tech' },
  });
  await apiJson('/profile/skills', {
    method: 'POST',
    token: candAuth.token,
    body: { skillId: javaSkill.id, proficiency: 5 },
  });

  await apiJson('/profile', { method: 'POST', token: empAuth.token });
  await apiJson('/profile/basic', {
    method: 'PUT',
    token: empAuth.token,
    body: { firstName: 'Rohan', lastName: 'Employee', phone: '9876500001', location: 'Hyderabad', bio: 'Full-stack dev' },
  });
  await apiJson('/profile/professional', {
    method: 'PUT',
    token: empAuth.token,
    body: { currentJobTitle: 'Senior Developer', yearsOfExperience: 5, education: 'B.E.' },
  });
  await apiJson('/profile/skills', {
    method: 'POST',
    token: empAuth.token,
    body: { skillId: javaSkill.id, proficiency: 5 },
  });
  await apiJson('/profile/skills', {
    method: 'POST',
    token: empAuth.token,
    body: { skillId: pgSkill.id, proficiency: 4 },
  });

  // Seed OPEN assessed job + OPEN unassessed job + lifecycle job (by HR)
  const assessedJobRes = await apiJson('/jobs', {
    method: 'POST',
    token: hrAuth.token,
    body: {
      title: 'Senior Java Spring Boot Engineer',
      description: 'Looking for Java and Spring Boot engineer with PostgreSQL and 2 years experience.',
      location: 'Bengaluru',
      employmentType: 'FULL_TIME',
      status: 'OPEN',
    },
  });
  const unassessedJobRes = await apiJson('/jobs', {
    method: 'POST',
    token: hrAuth.token,
    body: {
      title: 'Night Shift Dispatch Courier',
      description: 'Parcel handover across regional depot hubs.',
      location: 'Pune',
      employmentType: 'CONTRACT',
      status: 'OPEN',
    },
  });

  // Seed Manager 1 project + member + task + skill + assignment; and Manager 2 isolated project
  const proj1Res = await apiJson('/projects', {
    method: 'POST',
    token: mgr1Auth.token,
    body: {
      name: 'E2E Core Architecture',
      description: 'Primary Manager 1 workforce project',
      managerId: mgr1Auth.id,
    },
  });
  await apiJson(`/projects/${proj1Res.data.id}/status`, {
    method: 'PUT',
    token: mgr1Auth.token,
    body: { status: 'ACTIVE' },
  });
  await apiJson(`/projects/${proj1Res.data.id}/members`, {
    method: 'POST',
    token: mgr1Auth.token,
    body: { employeeId: empAuth.id, membershipRole: 'LEAD' },
  });

  const task1Res = await apiJson(`/projects/${proj1Res.data.id}/tasks`, {
    method: 'POST',
    token: mgr1Auth.token,
    body: {
      title: 'E2E Hardening Service',
      description: 'Implement API rate limiting and audit metrics.',
      status: 'TODO',
      priority: 'HIGH',
      estimatedHours: 10,
    },
  });
  await apiJson('/task-assignments', {
    method: 'POST',
    token: mgr1Auth.token,
    body: { taskId: task1Res.data.id, employeeId: empAuth.id },
  });

  const proj2Res = await apiJson('/projects', {
    method: 'POST',
    token: mgr2Auth.token,
    body: {
      name: 'E2E Isolated Manager2 Project',
      description: 'Secondary Manager 2 confidential initiative',
      managerId: mgr2Auth.id,
    },
  });
  await apiJson(`/projects/${proj2Res.data.id}/status`, {
    method: 'PUT',
    token: mgr2Auth.token,
    body: { status: 'ACTIVE' },
  });

  const state = {
    verifiedDatabase: E2E_DB_NAME,
    assessedJobId: assessedJobRes.data.id,
    unassessedJobId: unassessedJobRes.data.id,
    manager1ProjectId: proj1Res.data.id,
    manager2ProjectId: proj2Res.data.id,
    employeeTaskId: task1Res.data.id,
    employeeUserId: empAuth.id,
    manager1UserId: mgr1Auth.id,
    manager2UserId: mgr2Auth.id,
    adminUserId: adminAuth.id,
    javaSkillId: javaSkill.id,
  };

  fs.writeFileSync(E2E_STATE_FILE, JSON.stringify(state, null, 2), 'utf8');
  return state;
}

export function readE2eState() {
  return JSON.parse(fs.readFileSync(E2E_STATE_FILE, 'utf8'));
}
