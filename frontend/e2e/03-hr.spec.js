import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS, E2E_API_BASE } from './helpers/e2eConstants.js';

test('HR full workflow: analytics dashboard, jobs, create job, candidate recommendations, close lifecycle persistence, and RBAC', async ({
  page,
  loginAs,
  request,
  apiLoginToken,
}) => {
  const uniqueJobTitle = `E2E Cloud Reliability Engineer ${Date.now()}`;

  // 1 & 2. HR login & analytics dashboard
  await loginAs('hr', { expectedPath: '/hr' });
  await expect(page.getByRole('heading', { name: 'HR Administration Dashboard' })).toBeVisible();
  await expect(page.getByRole('banner').getByText(E2E_ACCOUNTS.hr.email)).toBeVisible();
  await expect(page.getByText('Active Job Postings')).toBeVisible();

  // 3 & 4. Open Jobs & inspect existing job
  await page.getByRole('link', { name: 'Jobs', exact: true }).click();
  await expect(page).toHaveURL(/\/jobs$/);
  await expect(page.getByText('Senior Java Spring Boot Engineer')).toBeVisible();

  // 5. Create a new job via UI
  await page.getByRole('link', { name: '+ Create Job' }).click();
  await expect(page).toHaveURL(/\/jobs\/new$/);

  await page.getByLabel(/job title/i).fill(uniqueJobTitle);
  await page.getByLabel(/employment type/i).selectOption('FULL_TIME');
  await page.getByLabel(/initial status/i).selectOption('OPEN');
  await page.getByLabel(/^location$/i).fill('Mumbai');
  await page
    .getByLabel(/job description/i)
    .fill('Seeking engineer experienced in Java, Spring Boot, and PostgreSQL.');
  await page.getByRole('button', { name: 'Publish Job Vacancy' }).click();

  await expect(page).toHaveURL(/\/jobs\/\d+$/);
  const createdJobUrl = page.url();
  await expect(page.getByRole('heading', { name: uniqueJobTitle })).toBeVisible();
  await expect(page.getByText('Asha Candidate')).toBeVisible();

  // 6. Open Recommendations Hub and generate candidate recommendations for a job
  await page.getByRole('link', { name: 'Recommendations', exact: true }).click();
  await expect(page).toHaveURL(/\/recommendations/);

  const targetJobOption = page.locator('select option', { hasText: uniqueJobTitle });
  await expect(targetJobOption).toHaveCount(1);
  const targetJobId = await targetJobOption.getAttribute('value');
  await targetJobOption.locator('..').selectOption(targetJobId);

  await page.getByRole('button', { name: 'Generate Recommendations' }).click();
  await expect(page.getByText('Asha Candidate').first()).toBeVisible();

  // 7 & 8. Return to created job, close vacancy, and verify persistence across reload
  await page.goto(createdJobUrl);
  await expect(page.getByRole('heading', { name: uniqueJobTitle })).toBeVisible();

  page.once('dialog', (dialog) => dialog.accept());
  await page.getByRole('button', { name: /close vacancy/i }).click();
  await expect(page.getByRole('status')).toContainText('Job status updated to CLOSED.');

  await page.reload();
  await expect(page.getByRole('button', { name: /reopen vacancy/i })).toBeVisible();

  // 9. Verify HR cannot access Admin UI routes or endpoints
  await page.goto('/admin/users');
  await expect(page).toHaveURL(/\/unauthorized$/);

  const hrToken = await apiLoginToken('hr');
  const adminRes = await request.get(`${E2E_API_BASE}/admin/users`, {
    headers: { Authorization: `Bearer ${hrToken}` },
  });
  expect(adminRes.status()).toBe(403);
});
