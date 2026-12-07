import { test, expect } from './fixtures/authFixtures.js';
import {
  VIEWPORTS,
  assertPageResponsiveIntegrity,
  assertModalFitsViewport,
  assertTableContained,
  saveResponsiveScreenshot,
} from './helpers/responsiveHelpers.js';

const DESKTOP_AND_MOBILE_SAMPLE = [
  VIEWPORTS[0], // 320x568
  VIEWPORTS[1], // 375x812
  VIEWPORTS[2], // 430x932
  VIEWPORTS[3], // 768x1024
  VIEWPORTS[4], // 1024x768
  VIEWPORTS[5], // 1366x768
  VIEWPORTS[6], // 1920x1080
];

test.describe('Responsive Role Workspaces, Modals, Tables & Navigation', () => {
  test('CANDIDATE routes & mobile drawer adapt cleanly across all 7 viewports + live resize', async ({
    page,
    loginAs,
    e2eState,
  }) => {
    await loginAs('candidate', { expectedPath: '/candidate' });

    const candidateRoutes = [
      { path: '/candidate', heading: 'Candidate Dashboard' },
      { path: '/profile', heading: 'My Profile' },
      { path: '/jobs/recommended', heading: 'Recommended Jobs' },
      { path: `/jobs/${e2eState.assessedJobId}`, heading: 'Senior Java Spring Boot Engineer' },
      { path: '/applications', heading: 'My Job Applications' },
    ];

    for (const vp of DESKTOP_AND_MOBILE_SAMPLE) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      for (const route of candidateRoutes) {
        await page.goto(route.path);
        await expect(page.getByRole('heading', { name: route.heading })).toBeVisible();
        await assertPageResponsiveIntegrity(page, {
          label: `CANDIDATE ${route.path}`,
          viewport: vp,
        });
      }

      if (vp.width === 320 || vp.width === 768 || vp.width === 1366) {
        await page.goto('/jobs/recommended');
        await expect(page.getByText(/Match:/i).first()).toBeVisible();
        await saveResponsiveScreenshot(page, `candidate-recommended-${vp.name}.png`);
      }
    }

    // Mobile drawer interaction + close at 320x568 and dynamic resize back to 1366x768
    await page.setViewportSize({ width: 320, height: 568 });
    await page.goto('/candidate');
    await page.getByRole('button', { name: 'Open sidebar navigation' }).click();
    const drawerDialog = page.getByRole('dialog');
    await expect(drawerDialog).toBeVisible();
    await drawerDialog.getByRole('link', { name: 'Recommended Jobs' }).click();
    await expect(page).toHaveURL(/\/jobs\/recommended$/);
    await expect(drawerDialog).toBeHidden();

    // Dynamic resize check without reload
    await page.setViewportSize({ width: 1366, height: 768 });
    await assertPageResponsiveIntegrity(page, {
      label: 'CANDIDATE resized desktop',
      viewport: { width: 1366, height: 768 },
    });
  });

  test('EMPLOYEE routes (/employee, /tasks/my, /tasks/:id, /projects) & Execution Modal fit across all 7 viewports', async ({
    page,
    loginAs,
    e2eState,
  }) => {
    await loginAs('employee', { expectedPath: '/employee' });

    const employeeRoutes = [
      { path: '/employee', heading: 'Employee Dashboard' },
      { path: '/tasks/my', heading: 'My Tasks' },
      { path: `/tasks/${e2eState.employeeTaskId}`, heading: 'E2E Hardening Service' },
      { path: '/projects', heading: 'My Enrolled Projects' },
    ];

    for (const vp of DESKTOP_AND_MOBILE_SAMPLE) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      for (const route of employeeRoutes) {
        await page.goto(route.path);
        await expect(page.getByRole('heading', { name: route.heading })).toBeVisible();
        await assertPageResponsiveIntegrity(page, {
          label: `EMPLOYEE ${route.path}`,
          viewport: vp,
        });
      }

      if (vp.width === 320 || vp.width === 768) {
        await page.goto('/tasks/my');
        await expect(page.getByText('E2E Hardening Service')).toBeVisible();
        await page.getByRole('button', { name: /update progress/i }).click();
        const modal = page.getByRole('dialog');
        await assertModalFitsViewport(page, modal, vp, 'TaskExecutionModal');
        await modal.getByRole('button', { name: 'Cancel' }).click();
        await expect(modal).toBeHidden();
      }
    }
  });

  test('HR routes (/hr, /jobs, /jobs/new, /jobs/:id, /recommendations) fit across all 7 viewports', async ({
    page,
    loginAs,
    e2eState,
  }) => {
    await loginAs('hr', { expectedPath: '/hr' });

    const hrRoutes = [
      { path: '/hr', heading: 'HR Administration Dashboard' },
      { path: '/jobs', heading: 'Job Opportunities' },
      { path: '/jobs/new', heading: 'Create Job Vacancy' },
      { path: `/jobs/${e2eState.assessedJobId}`, heading: 'Senior Java Spring Boot Engineer' },
      { path: '/recommendations', heading: 'Recommendations & Workforce Intelligence' },
    ];

    for (const vp of DESKTOP_AND_MOBILE_SAMPLE) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      for (const route of hrRoutes) {
        await page.goto(route.path);
        await expect(page.getByRole('heading', { name: route.heading })).toBeVisible();
        await assertPageResponsiveIntegrity(page, {
          label: `HR ${route.path}`,
          viewport: vp,
        });
      }
    }

    // Verify Recommendations tabs & controls at Small Mobile (320px) and Desktop (1366px)
    await page.setViewportSize({ width: 320, height: 568 });
    await page.goto('/recommendations');
    await page.getByRole('button', { name: 'Recommendation History' }).click();
    await expect(page.getByText(/Recommendation History & Audit Log/i)).toBeVisible();
    await assertPageResponsiveIntegrity(page, {
      label: 'HR /recommendations?tab=history',
      viewport: { width: 320, height: 568 },
    });
  });

  test('MANAGER routes (/manager, /projects, /team-formation) & evaluation tables/cards fit across all 7 viewports', async ({
    page,
    loginAs,
  }) => {
    await loginAs('manager1', { expectedPath: '/manager' });

    // Trigger team formation evaluation once, then inspect layout responsiveness across viewports
    for (const vp of DESKTOP_AND_MOBILE_SAMPLE) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      await page.goto('/manager');
      await expect(page.getByRole('heading', { name: 'Manager Dashboard' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'MANAGER /manager', viewport: vp });

      await page.goto('/projects');
      await expect(page.getByRole('heading', { name: 'Workforce Projects' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'MANAGER /projects', viewport: vp });

      await page.goto('/team-formation');
      await expect(page.getByRole('heading', { name: 'Project Team Formation' })).toBeVisible();
      await expect(page.locator('#project-selector')).toBeVisible();

      // Add a skill chip so the chip row is tested on every viewport
      await page.getByPlaceholder(/Search canonical skills/i).fill('Spring Boot');
      const springOption = page.getByRole('button', { name: 'Spring Boot', exact: true });
      if (await springOption.isVisible()) {
        await springOption.click();
      }
      await assertPageResponsiveIntegrity(page, {
        label: 'MANAGER /team-formation config',
        viewport: vp,
      });

      if (vp.width === 320 || vp.width === 768 || vp.width === 1366) {
        await page.getByRole('button', { name: /Evaluate Team Readiness/i }).click();
        await expect(page.getByText(/3\. Team Readiness/i)).toBeVisible();
        await assertTableContained(
          page,
          page.locator('table').first(),
          vp,
          'Manager TeamFormation evaluation table'
        );
        await saveResponsiveScreenshot(page, `manager-team-formation-${vp.name}.png`);
      }
    }
  });

  test('ADMIN routes (/admin, /admin/users), user table, pagination & modals fit cleanly across all 7 viewports', async ({
    page,
    loginAs,
  }) => {
    await loginAs('admin', { expectedPath: '/admin' });

    for (const vp of DESKTOP_AND_MOBILE_SAMPLE) {
      await page.setViewportSize({ width: vp.width, height: vp.height });

      await page.goto('/admin');
      await expect(page.getByRole('heading', { name: 'System Administration Dashboard' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'ADMIN /admin', viewport: vp });

      await page.goto('/admin/users');
      await expect(page.getByRole('heading', { name: 'User & Role Administration' })).toBeVisible();
      const usersTable = page.getByRole('table');
      await assertTableContained(page, usersTable, vp, 'ADMIN /admin/users table');
      await assertPageResponsiveIntegrity(page, { label: 'ADMIN /admin/users', viewport: vp });

      if (vp.width === 320 || vp.width === 375 || vp.width === 768) {
        await saveResponsiveScreenshot(page, `admin-users-${vp.name}.png`);

        // Verify Details modal is accessible & not top-clipped on small viewports
        await page.getByRole('button', { name: 'Details' }).first().click();
        const detailsDialog = page.locator('div.fixed.inset-0', {
          hasText: 'User Administrative Details',
        });
        await assertModalFitsViewport(page, detailsDialog, vp, 'Admin User Details Modal');
        await detailsDialog.getByRole('button', { name: 'Close' }).click();
        await expect(detailsDialog).toBeHidden();

        // Verify Role Change modal fits cleanly
        await page.getByRole('button', { name: 'Role' }).first().click();
        const roleDialog = page.locator('div.fixed.inset-0', { hasText: 'Change User Role' });
        await assertModalFitsViewport(page, roleDialog, vp, 'Admin Change Role Modal');
        await roleDialog.getByRole('button', { name: 'Cancel' }).click();
        await expect(roleDialog).toBeHidden();
      }
    }
  });
});
