import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS, E2E_API_BASE } from './helpers/e2eConstants.js';

test('Admin full workflow: dashboard health, user search/filter/details, role update, reversible deactivation, self-safeguards, and non-admin block', async ({
  page,
  loginAs,
  request,
  apiLoginToken,
  e2eState,
}) => {
  // 1 & 2. Admin login & system health readiness
  await loginAs('admin', { expectedPath: '/admin' });
  await expect(page.getByRole('heading', { name: 'System Administration Dashboard' })).toBeVisible();
  await expect(page.getByText('Operational', { exact: true })).toBeVisible();
  await expect(page.getByText('PostgreSQL & Spring Boot UP')).toBeVisible();

  // 3. Open Admin User Management
  await page.getByRole('navigation').getByRole('link', { name: 'User Management' }).click();
  await expect(page).toHaveURL(/\/admin\/users$/);
  await expect(page.getByRole('table').getByText(E2E_ACCOUNTS.admin.email, { exact: true })).toBeVisible();
  await expect(page.getByText('You', { exact: true })).toBeVisible();

  // Verify self-deactivation button is disabled in UI
  const adminRow = page.locator('tr', { hasText: E2E_ACCOUNTS.admin.email });
  await expect(adminRow.getByRole('button', { name: 'Deactivate' })).toBeDisabled();

  // Verify backend last-admin demotion and self-deactivation safeguards
  const adminToken = await apiLoginToken('admin');
  const selfDemoteRes = await request.put(
    `${E2E_API_BASE}/admin/users/${e2eState.adminUserId}/role`,
    {
      headers: { Authorization: `Bearer ${adminToken}` },
      data: { role: 'HR' },
    }
  );
  expect(selfDemoteRes.status()).toBeGreaterThanOrEqual(400);
  expect(selfDemoteRes.status()).toBeLessThan(500);

  const selfDisableRes = await request.put(
    `${E2E_API_BASE}/admin/users/${e2eState.adminUserId}/status`,
    {
      headers: { Authorization: `Bearer ${adminToken}` },
      data: { enabled: false },
    }
  );
  expect(selfDisableRes.status()).toBeGreaterThanOrEqual(400);
  expect(selfDisableRes.status()).toBeLessThan(500);

  // 4. Search & filter for disposable target account
  await page.getByPlaceholder('Search by email or name...').fill('e2e.target');
  await page.getByRole('button', { name: 'Search' }).click();
  const targetRow = page.locator('tr', { hasText: E2E_ACCOUNTS.target.email });
  await expect(targetRow).toBeVisible();

  // 5. Open User Details modal
  await targetRow.getByRole('button', { name: 'Details' }).click();
  await expect(page.getByRole('heading', { name: 'User Administrative Details' })).toBeVisible();
  await expect(page.getByText(E2E_ACCOUNTS.target.email).last()).toBeVisible();
  await page.getByRole('button', { name: 'Close' }).click();

  // 6. Update role on disposable target account (CANDIDATE -> EMPLOYEE) and verify persistence
  await targetRow.getByRole('button', { name: 'Role' }).click();
  await expect(page.getByRole('heading', { name: 'Change User Role' })).toBeVisible();
  await page.locator('div.fixed select').selectOption('EMPLOYEE');
  await page.getByRole('button', { name: 'Confirm Role Change' }).click();
  await expect(
    page.getByText(`Successfully updated role for ${E2E_ACCOUNTS.target.email} to EMPLOYEE.`)
  ).toBeVisible();

  await page.reload();
  await page.getByPlaceholder('Search by email or name...').fill('e2e.target');
  await page.getByRole('button', { name: 'Search' }).click();
  const updatedRow = page.locator('tr', { hasText: E2E_ACCOUNTS.target.email });
  await expect(updatedRow).toContainText('EMPLOYEE');

  // 7. Deactivate disposable user, confirm login is blocked, then reactivate cleanly
  await updatedRow.getByRole('button', { name: 'Deactivate' }).click();
  await page.getByRole('button', { name: 'Confirm Deactivation' }).click();
  await expect(
    page.getByText(`Successfully deactivated account for ${E2E_ACCOUNTS.target.email}.`)
  ).toBeVisible();

  const deactivatedLoginRes = await request.post(`${E2E_API_BASE}/auth/login`, {
    data: {
      email: E2E_ACCOUNTS.target.email,
      password: E2E_ACCOUNTS.target.password,
    },
  });
  expect(deactivatedLoginRes.status()).toBe(401);

  await updatedRow.getByRole('button', { name: 'Activate' }).click();
  await page.getByRole('button', { name: 'Confirm Activation' }).click();
  await expect(
    page.getByText(`Successfully activated account for ${E2E_ACCOUNTS.target.email}.`)
  ).toBeVisible();

  // Restore role back to CANDIDATE cleanly
  await updatedRow.getByRole('button', { name: 'Role' }).click();
  await page.locator('div.fixed select').selectOption('CANDIDATE');
  await page.getByRole('button', { name: 'Confirm Role Change' }).click();
  await expect(updatedRow).toContainText('CANDIDATE');

  // 9. Verify non-admin role blocked from admin endpoints and UI
  const candToken = await apiLoginToken('candidate');
  const forbiddenRes = await request.get(`${E2E_API_BASE}/admin/users`, {
    headers: { Authorization: `Bearer ${candToken}` },
  });
  expect(forbiddenRes.status()).toBe(403);
});
