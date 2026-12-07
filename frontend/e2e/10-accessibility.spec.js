import AxeBuilder from '@axe-core/playwright';
import { test, expect } from './fixtures/authFixtures.js';

const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'];

async function waitForPageReady(page) {
  await page.waitForLoadState('domcontentloaded');
  await page.waitForTimeout(250);
  const loadingIndicators = page.locator('[role="status"]:has-text("Loading"), [role="status"]:has-text("Fetching")');
  const count = await loadingIndicators.count();
  if (count > 0) {
    await loadingIndicators.first().waitFor({ state: 'hidden', timeout: 10000 }).catch(() => {});
  }
  await page.waitForTimeout(150);
}

function formatViolations(routeLabel, violations) {
  return violations.map((v) => ({
    route: routeLabel,
    id: v.id,
    impact: v.impact,
    help: v.help,
    helpUrl: v.helpUrl,
    nodesCount: v.nodes.length,
    targets: v.nodes.slice(0, 4).map((n) => n.target.join(' ')),
  }));
}

async function runAxeScan(page, routeLabel, { includeSelector } = {}) {
  await waitForPageReady(page);
  let builder = new AxeBuilder({ page }).withTags(WCAG_TAGS);
  if (includeSelector) {
    builder = builder.include(includeSelector);
  }
  const results = await builder.analyze();
  const formatted = formatViolations(routeLabel, results.violations);
  return formatted;
}

async function collectAudit(routes, scanFn) {
  const allViolations = [];
  for (const item of routes) {
    const found = await scanFn(item);
    allViolations.push(...found);
  }
  return allViolations;
}

test.describe('Stage 12.8.6 — WCAG 2.2 AA Accessibility & Usability Audit', () => {
  test('Public routes (/, /login, /register) pass axe-core WCAG 2.2 AA scans including error states', async ({
    page,
  }) => {
    const violations = [];

    await page.setViewportSize({ width: 1366, height: 768 });

    // Home /
    await page.goto('/');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    violations.push(...(await runAxeScan(page, 'Public /')));

    // Login /login (clean + validation errors + server error)
    await page.goto('/login');
    await expect(page.getByRole('heading', { level: 1, name: 'Sign In to TaskMatch' })).toBeVisible();
    violations.push(...(await runAxeScan(page, 'Public /login (initial)')));

    await page.getByRole('button', { name: 'Sign In' }).click();
    await expect(page.getByText('Email is required')).toBeVisible();
    violations.push(...(await runAxeScan(page, 'Public /login (validation errors)')));

    // Register /register (clean + validation errors)
    await page.goto('/register');
    await expect(page.getByRole('heading', { level: 1, name: 'Create TaskMatch Account' })).toBeVisible();
    violations.push(...(await runAxeScan(page, 'Public /register (initial)')));

    await page.getByRole('button', { name: 'Create Account' }).click();
    await expect(page.getByText('Email is required')).toBeVisible();
    violations.push(...(await runAxeScan(page, 'Public /register (validation errors)')));

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('CANDIDATE role routes pass axe-core WCAG 2.2 AA scans', async ({
    page,
    loginAs,
    e2eState,
  }) => {
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('candidate', { expectedPath: '/candidate' });

    const routes = [
      '/candidate',
      '/profile',
      '/jobs',
      '/jobs/recommended',
      `/jobs/${e2eState.assessedJobId}`,
      '/applications',
      '/notifications',
    ];

    const violations = await collectAudit(routes, async (route) => {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      return runAxeScan(page, `CANDIDATE ${route}`);
    });

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('EMPLOYEE role routes and TaskExecutionModal pass axe-core WCAG 2.2 AA scans', async ({
    page,
    loginAs,
    e2eState,
  }) => {
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('employee', { expectedPath: '/employee' });

    const routes = [
      '/employee',
      '/profile',
      '/projects',
      `/projects/${e2eState.manager1ProjectId}`,
      '/tasks/my',
      '/notifications',
    ];

    const violations = await collectAudit(routes, async (route) => {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      return runAxeScan(page, `EMPLOYEE ${route}`);
    });

    // Open TaskExecutionModal on /tasks/my
    await page.goto('/tasks/my');
    const updateBtn = page.getByRole('button', { name: /Update Progress/i }).first();
    await expect(updateBtn).toBeVisible();
    await updateBtn.click();
    const modal = page.getByRole('dialog');
    await expect(modal).toBeVisible();
    violations.push(...(await runAxeScan(page, 'EMPLOYEE /tasks/my [TaskExecutionModal]')));

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('HR role routes (including /jobs/new and /recommendations tabs) pass axe-core WCAG 2.2 AA scans', async ({
    page,
    loginAs,
  }) => {
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('hr', { expectedPath: '/hr' });

    const routes = ['/hr', '/jobs', '/jobs/new', '/recommendations', '/notifications'];
    const violations = await collectAudit(routes, async (route) => {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      return runAxeScan(page, `HR ${route}`);
    });

    // Scan HR Recommendations tabs
    await page.goto('/recommendations');
    await expect(page.locator('main')).toBeVisible();
    for (const tabLabel of ['AI Strategy Readiness', 'Recommendation History']) {
      const tab = page.getByRole('tab', { name: tabLabel }).or(page.getByRole('button', { name: tabLabel }));
      if ((await tab.count()) > 0) {
        await tab.first().click();
        violations.push(...(await runAxeScan(page, `HR /recommendations [tab: ${tabLabel}]`)));
      }
    }

    // Open Feedback modal if a feedback button exists in history
    const feedbackBtn = page.getByRole('button', { name: /Feedback|Record Feedback|Edit Feedback/i }).first();
    if ((await feedbackBtn.count()) > 0) {
      await feedbackBtn.click();
      const modal = page.getByRole('dialog');
      if ((await modal.count()) > 0) {
        await expect(modal).toBeVisible();
        violations.push(...(await runAxeScan(page, 'HR /recommendations [RecommendationFeedbackModal]')));
      }
    }

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('MANAGER role routes (team formation, tasks, analytics, recommendations) pass axe-core WCAG 2.2 AA scans', async ({
    page,
    loginAs,
  }) => {
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('manager1', { expectedPath: '/manager' });

    const routes = [
      '/manager',
      '/projects',
      '/projects/new',
      '/team-formation',
      '/tasks',
      '/recommendations',
      '/analytics',
      '/notifications',
    ];

    const violations = await collectAudit(routes, async (route) => {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      return runAxeScan(page, `MANAGER ${route}`);
    });

    // Analytics secondary tabs
    await page.goto('/analytics');
    await expect(page.locator('main')).toBeVisible();
    for (const tabLabel of ['Project Staffing', 'Skill Matrix', 'Workload']) {
      const tab = page.getByRole('tab', { name: new RegExp(tabLabel, 'i') }).or(
        page.getByRole('button', { name: new RegExp(tabLabel, 'i') })
      );
      if ((await tab.count()) > 0) {
        await tab.first().click();
        violations.push(...(await runAxeScan(page, `MANAGER /analytics [tab: ${tabLabel}]`)));
      }
    }

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('ADMIN role routes and AdminUsersPage modals pass axe-core WCAG 2.2 AA scans', async ({
    page,
    loginAs,
  }) => {
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('admin', { expectedPath: '/admin' });

    const routes = ['/admin', '/admin/users', '/recommendations', '/analytics'];
    const violations = await collectAudit(routes, async (route) => {
      await page.goto(route);
      await expect(page.locator('main')).toBeVisible();
      return runAxeScan(page, `ADMIN ${route}`);
    });

    // Scan AdminUsersPage modals (Inspect Details, Change Role, Activate/Deactivate)
    await page.goto('/admin/users');
    await waitForPageReady(page);

    const inspectBtn = page.getByRole('button', { name: /Details|Inspect/i }).first();
    await expect(inspectBtn).toBeVisible();
    await inspectBtn.click();
    violations.push(...(await runAxeScan(page, 'ADMIN /admin/users [Details Modal]')));
    await page.getByRole('button', { name: 'Close', exact: true }).click();

    const changeRoleBtn = page.getByRole('button', { name: /Role/i }).first();
    await expect(changeRoleBtn).toBeVisible();
    await changeRoleBtn.click();
    violations.push(...(await runAxeScan(page, 'ADMIN /admin/users [Role Modal]')));
    await page.getByRole('button', { name: 'Cancel', exact: true }).click();

    const statusBtn = page.getByRole('button', { name: /Deactivate|Activate/i }).first();
    await expect(statusBtn).toBeVisible();
    await statusBtn.click();
    violations.push(...(await runAxeScan(page, 'ADMIN /admin/users [Status Modal]')));

    expect(violations, JSON.stringify(violations, null, 2)).toEqual([]);
  });

  test('Keyboard navigation, skip links, focus management, dialogs, and tablist ARIA behavior', async ({
    page,
    loginAs,
  }) => {
    // 1. Skip link on PublicLayout /
    await page.setViewportSize({ width: 1366, height: 768 });
    await page.goto('/');
    await page.keyboard.press('Tab');
    const publicSkipLink = page.getByRole('link', { name: /Skip to main content/i });
    await expect(publicSkipLink).toBeFocused();
    await page.keyboard.press('Enter');
    await expect(page.locator('main#main-content')).toBeFocused();

    // 2. Keyboard navigation & focus-visible on Login form + aria-invalid/aria-describedby wiring
    await page.goto('/login');
    const emailInput = page.getByLabel(/Email Address/i);
    const passwordInput = page.getByLabel(/^Password/i);
    await emailInput.focus();
    await page.keyboard.press('Enter');
    await expect(page.getByText('Email is required')).toBeVisible();
    await expect(emailInput).toHaveAttribute('aria-invalid', 'true');
    await expect(passwordInput).toHaveAttribute('aria-invalid', 'true');
    const emailDescribedBy = await emailInput.getAttribute('aria-describedby');
    const passwordDescribedBy = await passwordInput.getAttribute('aria-describedby');
    expect(emailDescribedBy).toBeTruthy();
    expect(passwordDescribedBy).toBeTruthy();
    await expect(page.locator(`#${emailDescribedBy}`)).toHaveText('Email is required');
    await expect(page.locator(`#${passwordDescribedBy}`)).toHaveText('Password is required');

    // Visible focus ring check on button
    const signInBtn = page.getByRole('button', { name: 'Sign In' });
    await signInBtn.focus();
    const btnFocusStyle = await signInBtn.evaluate((el) => {
      const style = window.getComputedStyle(el);
      return { outlineStyle: style.outlineStyle, boxShadow: style.boxShadow };
    });
    expect(btnFocusStyle.outlineStyle !== 'none' || btnFocusStyle.boxShadow !== 'none').toBeTruthy();

    // 3. Authenticated skip link & MobileSidebar dialog keyboard trap + Escape focus restore
    await loginAs('employee', { expectedPath: '/employee' });
    await page.keyboard.press('Tab');
    const appSkipLink = page.getByRole('link', { name: /Skip to main content/i });
    await expect(appSkipLink).toBeFocused();
    await page.keyboard.press('Enter');
    await expect(page.locator('main#main-content')).toBeFocused();

    // Mobile drawer focus lifecycle
    await page.setViewportSize({ width: 375, height: 812 });
    const openDrawerBtn = page.getByRole('button', { name: 'Open sidebar navigation' });
    await openDrawerBtn.focus();
    await page.keyboard.press('Enter');

    const drawer = page.getByRole('dialog');
    await expect(drawer).toBeVisible();
    const drawerAriaLabel = (await drawer.getAttribute('aria-label')) || (await drawer.getAttribute('aria-labelledby'));
    expect(drawerAriaLabel).toBeTruthy();

    // Verify focus moved inside drawer
    const insideDrawer = await drawer.evaluate((el) => el.contains(document.activeElement));
    expect(insideDrawer).toBeTruthy();

    // Close drawer via Escape -> focus returns to trigger button
    await page.keyboard.press('Escape');
    await expect(drawer).toBeHidden();
    await expect(openDrawerBtn).toBeFocused();

    // 4. TaskExecutionModal keyboard lifecycle & focus trap
    await page.setViewportSize({ width: 1366, height: 768 });
    await page.goto('/tasks/my');
    const updateBtn = page.getByRole('button', { name: /Update Progress/i }).first();
    await updateBtn.focus();
    await page.keyboard.press('Enter');

    const taskModal = page.getByRole('dialog');
    await expect(taskModal).toBeVisible();
    await expect(taskModal).toHaveAttribute('aria-labelledby', /.+/);
    const taskModalFocused = await taskModal.evaluate((el) => el.contains(document.activeElement));
    expect(taskModalFocused).toBeTruthy();

    await page.keyboard.press('Escape');
    await expect(taskModal).toBeHidden();
    await expect(updateBtn).toBeFocused();

    // 5. Tablist ARIA semantics on AnalyticsPage
    await loginAs('manager1', { expectedPath: '/manager' });
    await page.goto('/analytics');
    const tablist = page.getByRole('tablist');
    await expect(tablist).toBeVisible();
    const tabs = tablist.getByRole('tab');
    expect(await tabs.count()).toBeGreaterThanOrEqual(2);
    await expect(tabs.first()).toHaveAttribute('aria-selected', 'true');
  });

  test('Heading hierarchy, 320px reflow (zoom equivalent), and prefers-reduced-motion support', async ({
    page,
    loginAs,
  }) => {
    // Heading hierarchy helper (no skipped levels e.g. h1 -> h3)
    const checkHeadings = async (label) => {
      const levels = await page.evaluate(() =>
        Array.from(document.querySelectorAll('h1, h2, h3, h4, h5, h6'))
          .filter((el) => {
            const style = window.getComputedStyle(el);
            return style.display !== 'none' && style.visibility !== 'hidden';
          })
          .map((el) => Number(el.tagName.substring(1)))
      );
      expect(levels.filter((l) => l === 1).length, `${label} h1 count`).toBe(1);
      for (let i = 1; i < levels.length; i += 1) {
        expect(
          levels[i] - levels[i - 1],
          `${label} skipped heading level: h${levels[i - 1]} -> h${levels[i]}`
        ).toBeLessThanOrEqual(1);
      }
    };

    // Public reflow at 320px (400% of 1280px equivalent) + reduced motion
    await page.emulateMedia({ reducedMotion: 'reduce' });
    await page.setViewportSize({ width: 320, height: 568 });

    await page.goto('/');
    await waitForPageReady(page);
    await checkHeadings('Public /');
    const homeOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - window.innerWidth
    );
    expect(homeOverflow).toBeLessThanOrEqual(1);

    await page.goto('/login');
    await waitForPageReady(page);
    await checkHeadings('Public /login');
    const loginOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth - window.innerWidth
    );
    expect(loginOverflow).toBeLessThanOrEqual(1);

    // Check reduced-motion CSS overrides animate-pulse / transitions
    await page.goto('/');
    const pulseAnimDuration = await page.evaluate(() => {
      const el = document.querySelector('.animate-pulse');
      if (!el) return '0s';
      return window.getComputedStyle(el).animationDuration;
    });
    expect(parseFloat(pulseAnimDuration)).toBeLessThanOrEqual(0.001);

    // Authenticated headings across Analytics & Admin Users
    await page.setViewportSize({ width: 1366, height: 768 });
    await loginAs('manager1', { expectedPath: '/manager' });
    await page.goto('/analytics');
    await waitForPageReady(page);
    await checkHeadings('MANAGER /analytics');

    await page.goto('/recommendations');
    await waitForPageReady(page);
    await checkHeadings('MANAGER /recommendations');
  });
});
