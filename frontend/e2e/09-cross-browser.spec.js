import { test, expect } from './fixtures/authFixtures.js';
import { E2E_ACCOUNTS } from './helpers/e2eConstants.js';
import {
  assertPageResponsiveIntegrity,
  assertModalFitsViewport,
  assertTableContained,
} from './helpers/responsiveHelpers.js';

test.describe('Cross-Browser Compatibility Across Chromium, Firefox, and WebKit', () => {
  test('Public rendering, form validation, authenticated Nginx APIs, responsive mobile drawer, modals, tables, and logout', async ({
    page,
    loginAs,
  }, testInfo) => {
    const engine = testInfo.project.name;

    // 1. Landing & Login validation in desktop viewport
    await page.setViewportSize({ width: 1366, height: 768 });
    await page.goto('/');
    await expect(page.getByRole('heading', { name: /Intelligent Workforce Management/i })).toBeVisible();
    await assertPageResponsiveIntegrity(page, {
      label: `[${engine}] Public /`,
      viewport: { width: 1366, height: 768 },
    });

    await page.goto('/login');
    await page.getByRole('button', { name: 'Sign In' }).click();
    await expect(page.getByText('Email is required')).toBeVisible();

    // 2. Candidate login + Recommended Jobs dropdown & dashboard rendering
    await loginAs('candidate', { expectedPath: '/candidate' });
    await expect(page.getByRole('heading', { name: 'Candidate Dashboard' })).toBeVisible();
    await page.goto('/jobs/recommended');
    await expect(page.getByLabel(/Maximum number of recommended jobs/i)).toBeVisible();
    await page.getByLabel(/Maximum number of recommended jobs/i).selectOption('5');
    await expect(page.getByText(/Match:/i).first()).toBeVisible();

    // 3. Mobile responsive navigation drawer + resize back to desktop
    await page.setViewportSize({ width: 375, height: 812 });
    await page.getByRole('button', { name: 'Open sidebar navigation' }).click();
    const mobileDrawer = page.getByRole('dialog');
    await expect(mobileDrawer).toBeVisible();
    await mobileDrawer.getByRole('link', { name: 'My Applications' }).click();
    await expect(page).toHaveURL(/\/applications$/);
    await expect(mobileDrawer).toBeHidden();
    await assertPageResponsiveIntegrity(page, {
      label: `[${engine}] Mobile /applications`,
      viewport: { width: 375, height: 812 },
    });

    // Logout and verify protected route redirects to /login
    await page.getByRole('button', { name: 'Sign out of platform' }).click();
    await expect(page).toHaveURL(/\/login$/);
    await page.goto('/candidate');
    await expect(page).toHaveURL(/\/login$/);

    // 4. Employee task list + Execution modal open/close across engines
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('employee', { expectedPath: '/employee' });
    await page.goto('/tasks/my');
    await expect(page.getByText('E2E Hardening Service')).toBeVisible();
    await page.getByRole('button', { name: /update progress/i }).click();
    const taskModal = page.getByRole('dialog');
    await assertModalFitsViewport(
      page,
      taskModal,
      { width: 1366, height: 768 },
      `[${engine}] TaskExecutionModal`
    );
    await taskModal.getByRole('button', { name: 'Cancel' }).click();
    await expect(taskModal).toBeHidden();

    // 5. Manager team formation dropdown & evaluation
    await loginAs('manager1', { expectedPath: '/manager' });
    await page.goto('/team-formation');
    await expect(page.locator('#project-selector')).toBeVisible();
    await page.getByRole('button', { name: /Evaluate Team Readiness/i }).click();
    await expect(page.getByText(/3\. Team Readiness/i)).toBeVisible();

    // 6. HR jobs filter dropdowns & Recommendations Hub
    await loginAs('hr', { expectedPath: '/hr' });
    await page.goto('/jobs');
    await expect(page.getByText('Senior Java Spring Boot Engineer')).toBeVisible();
    await page.goto('/recommendations');
    await expect(page.getByRole('button', { name: 'Recommendation History' })).toBeVisible();

    // 7. Admin user table scrolling on mobile + Details modal across engines
    await loginAs('admin', { expectedPath: '/admin' });
    await page.goto('/admin/users');
    await page.setViewportSize({ width: 375, height: 812 });
    const adminTable = page.getByRole('table');
    await assertTableContained(
      page,
      adminTable,
      { width: 375, height: 812 },
      `[${engine}] Admin table mobile`
    );
    await expect(adminTable.locator('tr', { hasText: E2E_ACCOUNTS.admin.email })).toBeVisible();

    await page.getByRole('button', { name: 'Details' }).first().click();
    const detailsOverlay = page.locator('div.fixed.inset-0', {
      hasText: 'User Administrative Details',
    });
    await assertModalFitsViewport(
      page,
      detailsOverlay,
      { width: 375, height: 812 },
      `[${engine}] Admin Details Modal`
    );
    await detailsOverlay.getByRole('button', { name: 'Close' }).click();
    await expect(detailsOverlay).toBeHidden();
  });
});
