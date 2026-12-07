import { test, expect } from '@playwright/test';

test('Chromium browser launches and renders DOM cleanly', async ({ page, browserName }) => {
  expect(browserName).toBe('chromium');

  await page.setContent(`
    <!doctype html>
    <html lang="en">
      <head><title>TaskMatch Playwright Smoke</title></head>
      <body>
        <main>
          <h1>TaskMatch E2E Ready</h1>
          <button type="button" onclick="document.getElementById('status').textContent = 'Interactive OK'">
            Verify Browser
          </button>
          <p id="status" role="status">Pending</p>
        </main>
      </body>
    </html>
  `);

  await expect(page).toHaveTitle('TaskMatch Playwright Smoke');
  await expect(page.getByRole('heading', { name: 'TaskMatch E2E Ready' })).toBeVisible();

  await page.getByRole('button', { name: 'Verify Browser' }).click();
  await expect(page.getByRole('status')).toHaveText('Interactive OK');
});
