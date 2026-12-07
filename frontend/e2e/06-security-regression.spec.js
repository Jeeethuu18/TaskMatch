import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS, E2E_API_BASE } from './helpers/e2eConstants.js';

test.describe('Cross-role security and authorization regression', () => {
  test('unauthenticated requests return HTTP 401 and redirect protected routes to /login', async ({
    page,
    request,
  }) => {
    for (const protectedPath of ['/candidate', '/employee', '/hr', '/manager', '/admin/users']) {
      await page.goto(protectedPath);
      await expect(page).toHaveURL(/\/login$/);
    }

    for (const endpoint of ['/auth/me', '/admin/users', '/projects', '/recommendations/jobs/my']) {
      const res = await request.get(`${E2E_API_BASE}${endpoint}`);
      expect(res.status()).toBe(401);
    }
  });

  test('enforces strict role boundaries across Candidate, Employee, HR, and Manager in UI and HTTP APIs', async ({
    page,
    loginAs,
    request,
    apiLoginToken,
  }) => {
    // CANDIDATE boundary
    await loginAs('candidate', { expectedPath: '/candidate' });
    for (const forbiddenRoute of ['/hr', '/jobs/new', '/manager', '/team-formation', '/admin/users']) {
      await page.goto(forbiddenRoute);
      await expect(page).toHaveURL(/\/unauthorized$/);
    }
    const candToken = await apiLoginToken('candidate');
    expect((await request.get(`${E2E_API_BASE}/admin/users`, { headers: { Authorization: `Bearer ${candToken}` } })).status()).toBe(403);
    expect((await request.get(`${E2E_API_BASE}/projects`, { headers: { Authorization: `Bearer ${candToken}` } })).status()).toBe(403);
    expect((await request.get(`${E2E_API_BASE}/analytics/jobs`, { headers: { Authorization: `Bearer ${candToken}` } })).status()).toBe(403);

    // Logout clears token & revokes protected access
    await page.getByRole('button', { name: 'Sign out of platform' }).click();
    await expect(page).toHaveURL(/\/login$/);
    const storedAfterLogout = await page.evaluate(() => window.localStorage.getItem('taskmatch_token'));
    expect(storedAfterLogout).toBeNull();
    await page.goto('/candidate');
    await expect(page).toHaveURL(/\/login$/);

    // EMPLOYEE boundary
    await loginAs('employee', { expectedPath: '/employee' });
    for (const forbiddenRoute of ['/hr', '/jobs/new', '/manager', '/team-formation', '/admin/users']) {
      await page.goto(forbiddenRoute);
      await expect(page).toHaveURL(/\/unauthorized$/);
    }
    const empToken = await apiLoginToken('employee');
    expect((await request.get(`${E2E_API_BASE}/admin/users`, { headers: { Authorization: `Bearer ${empToken}` } })).status()).toBe(403);
    expect((await request.get(`${E2E_API_BASE}/analytics/jobs`, { headers: { Authorization: `Bearer ${empToken}` } })).status()).toBe(403);
    expect((await request.get(`${E2E_API_BASE}/projects/managed/summary`, { headers: { Authorization: `Bearer ${empToken}` } })).status()).toBe(403);

    // HR boundary
    await page.getByRole('button', { name: 'Sign out of platform' }).click();
    await loginAs('hr', { expectedPath: '/hr' });
    for (const forbiddenRoute of ['/manager', '/team-formation', '/admin', '/admin/users']) {
      await page.goto(forbiddenRoute);
      await expect(page).toHaveURL(/\/unauthorized$/);
    }
    const hrToken = await apiLoginToken('hr');
    expect((await request.get(`${E2E_API_BASE}/admin/users`, { headers: { Authorization: `Bearer ${hrToken}` } })).status()).toBe(403);
    expect((await request.get(`${E2E_API_BASE}/projects/managed/summary`, { headers: { Authorization: `Bearer ${hrToken}` } })).status()).toBe(403);

    // MANAGER boundary
    await page.getByRole('button', { name: 'Sign out of platform' }).click();
    await loginAs('manager1', { expectedPath: '/manager' });
    for (const forbiddenRoute of ['/admin', '/admin/users', '/jobs/new', '/hr']) {
      await page.goto(forbiddenRoute);
      await expect(page).toHaveURL(/\/unauthorized$/);
    }
    const mgrToken = await apiLoginToken('manager1');
    expect((await request.get(`${E2E_API_BASE}/admin/users`, { headers: { Authorization: `Bearer ${mgrToken}` } })).status()).toBe(403);
    expect(
      (
        await request.post(`${E2E_API_BASE}/jobs`, {
          headers: { Authorization: `Bearer ${mgrToken}` },
          data: {
            title: 'Unauthorized Manager Job',
            description: 'Should fail',
            employmentType: 'FULL_TIME',
            status: 'OPEN',
          },
        })
      ).status()
    ).toBe(403);
  });

  test('disabled user login is rejected in UI and API', async ({ page, request }) => {
    await page.goto('/login');
    await page.getByLabel(/email address/i).fill(E2E_ACCOUNTS.disabled.email);
    await page.getByLabel(/^password/i).fill(E2E_ACCOUNTS.disabled.password);
    await page.getByRole('button', { name: 'Sign In' }).click();

    await expect(page.getByRole('alert')).toContainText('Account is disabled');

    const disabledApiRes = await request.post(`${E2E_API_BASE}/auth/login`, {
      data: {
        email: E2E_ACCOUNTS.disabled.email,
        password: E2E_ACCOUNTS.disabled.password,
      },
    });
    expect(disabledApiRes.status()).toBe(401);
  });
});
