import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS, E2E_API_BASE } from './helpers/e2eConstants.js';

test('Employee full workflow: dashboard metrics, task execution persistence, projects, and route guards', async ({
  page,
  loginAs,
  request,
  apiLoginToken,
}) => {
  // 1. Employee login
  await loginAs('employee', { expectedPath: '/employee' });

  // 2. Dashboard loads live backend metrics
  await expect(page.getByRole('heading', { name: 'Employee Dashboard' })).toBeVisible();
  await expect(page.getByRole('banner').getByText(E2E_ACCOUNTS.employee.email)).toBeVisible();
  await expect(page.getByText('10.0h')).toBeVisible();

  // 3. Open My Tasks and inspect assigned task
  await page.getByRole('navigation').getByRole('link', { name: 'My Tasks' }).click();
  await expect(page).toHaveURL(/\/tasks\/my$/);
  await expect(page.getByText('E2E Hardening Service')).toBeVisible();

  // 4 & 5. Update task execution progress via modal
  await page.getByRole('button', { name: /update progress/i }).click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await page.getByRole('button', { name: '75%' }).click();
  await page.getByRole('button', { name: 'Save Execution Progress' }).click();

  await expect(page.getByRole('dialog')).toBeHidden();
  await expect(page.getByText('75%')).toBeVisible();

  // 6. Verify persisted state after reload
  await page.reload();
  await expect(page.getByText('E2E Hardening Service')).toBeVisible();
  await expect(page.getByText('75%')).toBeVisible();

  // 7. Open Enrolled Projects
  await page.getByRole('navigation').getByRole('link', { name: 'Projects' }).click();
  await expect(page).toHaveURL(/\/projects$/);
  await expect(page.getByText('E2E Core Architecture')).toBeVisible();

  // 8. Verify employee cannot access manager-only or admin-only routes / APIs
  await page.goto('/team-formation');
  await expect(page).toHaveURL(/\/unauthorized$/);

  await page.goto('/admin/users');
  await expect(page).toHaveURL(/\/unauthorized$/);

  const empToken = await apiLoginToken('employee');
  const mgrApiRes = await request.get(`${E2E_API_BASE}/projects/managed/summary`, {
    headers: { Authorization: `Bearer ${empToken}` },
  });
  expect(mgrApiRes.status()).toBe(403);

  const adminApiRes = await request.get(`${E2E_API_BASE}/admin/users`, {
    headers: { Authorization: `Bearer ${empToken}` },
  });
  expect(adminApiRes.status()).toBe(403);
});
