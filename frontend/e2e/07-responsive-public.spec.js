import { test, expect } from './fixtures/authFixtures.js';
import {
  VIEWPORTS,
  assertPageResponsiveIntegrity,
  saveResponsiveScreenshot,
} from './helpers/responsiveHelpers.js';

const REPRESENTATIVE_SHOT_VIEWPORTS = new Set(['small-mobile', 'tablet', 'desktop']);

test.describe('Responsive Public Pages Across Full Viewport Matrix', () => {
  for (const viewport of VIEWPORTS) {
    test(`Public /, /login, and /register render cleanly at ${viewport.category} (${viewport.width}x${viewport.height})`, async ({
      page,
    }, testInfo) => {
      await page.setViewportSize({ width: viewport.width, height: viewport.height });

      // 1. Landing Page /
      await page.goto('/');
      await expect(page.getByRole('heading', { name: /Intelligent Workforce Management/i })).toBeVisible();
      await expect(page.locator('footer')).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'Public Home /', viewport });

      if (
        testInfo.project.name === 'chromium' &&
        REPRESENTATIVE_SHOT_VIEWPORTS.has(viewport.name)
      ) {
        await saveResponsiveScreenshot(page, `public-home-${viewport.name}.png`);
      }

      // 2. Login Page /login
      await page.goto('/login');
      await expect(page.getByRole('heading', { name: 'Sign In to TaskMatch' })).toBeVisible();
      await expect(page.getByLabel(/email address/i)).toBeVisible();
      await expect(page.getByRole('button', { name: 'Sign In' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'Public /login', viewport });

      // 3. Register Page /register
      await page.goto('/register');
      await expect(page.getByRole('heading', { name: 'Create TaskMatch Account' })).toBeVisible();
      await expect(page.getByLabel(/account role/i)).toBeVisible();
      await expect(page.getByRole('button', { name: 'Create Account' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'Public /register', viewport });
    });
  }

  test('Authenticated PublicLayout navigation adapts without clipping across 320px, 768px, and 1366px and supports dynamic resize', async ({
    page,
    loginAs,
  }) => {
    await loginAs('candidate', { expectedPath: '/candidate' });

    for (const vp of [
      { name: 'small-mobile', width: 320, height: 568 },
      { name: 'tablet', width: 768, height: 1024 },
      { name: 'desktop', width: 1366, height: 768 },
    ]) {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      await page.goto('/');
      await expect(page.getByRole('link', { name: /Dashboard/i })).toBeVisible();
      await expect(page.getByRole('button', { name: 'Sign Out' })).toBeVisible();
      await assertPageResponsiveIntegrity(page, { label: 'Authenticated Public Header /', viewport: vp });
    }
  });
});
