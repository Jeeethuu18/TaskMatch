import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS, E2E_API_BASE } from './helpers/e2eConstants.js';

test('Manager full workflow: dashboard, managed projects, team formation evaluation & selection, and cross-manager ownership isolation', async ({
  page,
  loginAs,
  request,
  apiLoginToken,
  e2eState,
}) => {
  // 1 & 2. Manager 1 login & dashboard metrics
  await loginAs('manager1', { expectedPath: '/manager' });
  await expect(page.getByRole('heading', { name: 'Manager Dashboard' })).toBeVisible();
  await expect(page.getByRole('banner').getByText(E2E_ACCOUNTS.manager1.email)).toBeVisible();
  await expect(page.getByText('1 total managed projects')).toBeVisible();

  // 3. Open managed projects
  await page.getByRole('link', { name: 'Projects', exact: true }).click();
  await expect(page).toHaveURL(/\/projects$/);
  await expect(page.getByText('E2E Core Architecture')).toBeVisible();

  // 4 & 5. Open Team Formation and select owned project
  await page.getByRole('link', { name: 'Team Formation', exact: true }).click();
  await expect(page).toHaveURL(/\/team-formation$/);

  await expect(page.getByText('Primary Manager 1 workforce project')).toBeVisible();
  await expect(
    page.getByRole('option', { name: /E2E Isolated Manager2 Project/ })
  ).toHaveCount(0);

  // Also reload /team-formation to exercise Stage 12.8.3A JWT bootstrap manager ownership retention
  await page.reload();
  await expect(page.getByText('Primary Manager 1 workforce project')).toBeVisible();

  // 6 & 7. Configure skill requirement (Java) and evaluate team formation
  await page.getByPlaceholder(/search canonical skills/i).fill('Java');
  await page.getByRole('button', { name: 'Java', exact: true }).click();

  const teamSizeInput = page.getByLabel(/target team size/i);
  await teamSizeInput.fill('1');

  await page.getByRole('button', { name: 'Evaluate Team Readiness' }).click();

  // 8. Verify returned candidate recommendations & readiness results
  await expect(page.getByRole('heading', { name: /team readiness & candidate snapshot/i })).toBeVisible();
  await expect(page.getByText(E2E_ACCOUNTS.employee.email)).toBeVisible();
  await expect(page.getByText('100.0%').first()).toBeVisible();

  // 9. Perform team selection through confirmation modal
  await page.getByRole('button', { name: /optimize & select team/i }).click();
  await expect(
    page.getByRole('heading', { name: 'Confirm Team Selection Optimization' })
  ).toBeVisible();
  await page.getByRole('button', { name: 'Confirm & Select' }).click();

  await expect(page.getByRole('heading', { name: /recommended team selection/i })).toBeVisible();
  await expect(page.getByText('SELECTED', { exact: true })).toBeVisible();
  await expect(page.getByText('Rohan Employee').first()).toBeVisible();

  // 10. Sign out and verify Manager 2 cannot view or access Manager 1's project / team-formation APIs
  await page.getByRole('button', { name: 'Sign out of platform' }).click();
  await loginAs('manager2', { expectedPath: '/manager' });

  await page.getByRole('link', { name: 'Team Formation', exact: true }).click();
  await expect(page.getByText('Secondary Manager 2 confidential initiative')).toBeVisible();
  await expect(page.getByRole('option', { name: /E2E Core Architecture/ })).toHaveCount(0);

  const mgr2Token = await apiLoginToken('manager2');
  const crossListRes = await request.get(
    `${E2E_API_BASE}/projects?managerId=${e2eState.manager1UserId}`,
    { headers: { Authorization: `Bearer ${mgr2Token}` } }
  );
  expect(crossListRes.status()).toBe(403);

  const crossEvalRes = await request.post(
    `${E2E_API_BASE}/projects/${e2eState.manager1ProjectId}/team-formation/evaluate`,
    {
      headers: { Authorization: `Bearer ${mgr2Token}` },
      data: {
        projectId: e2eState.manager1ProjectId,
        requestedTeamSize: 1,
        requiredSkillIds: [e2eState.javaSkillId],
        requiredSkillProficiencies: { [e2eState.javaSkillId]: 3 },
      },
    }
  );
  expect(crossEvalRes.status()).toBe(403);

  const crossCandRes = await request.get(
    `${E2E_API_BASE}/projects/${e2eState.manager1ProjectId}/team-formation/candidates`,
    { headers: { Authorization: `Bearer ${mgr2Token}` } }
  );
  expect(crossCandRes.status()).toBe(403);
});
