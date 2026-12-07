import { test as base, expect } from '@playwright/test';
import { E2E_ACCOUNTS, E2E_API_BASE } from '../helpers/e2eConstants.js';
import { readE2eState } from '../helpers/e2eDbAndSeed.js';

export const test = base.extend({
  e2eState: async ({}, use) => {
    await use(readE2eState());
  },

  loginAs: async ({ page }, use) => {
    const loginFn = async (accountKey, { expectedPath } = {}) => {
      const account = typeof accountKey === 'string' ? E2E_ACCOUNTS[accountKey] : accountKey;
      if (!account) {
        throw new Error(`Unknown E2E account key: ${String(accountKey)}`);
      }

      if (page.url().includes('/login')) {
        await page.goto('/');
      }
      await page.goto('/login');
      await page.getByLabel(/email address/i).fill(account.email);
      await page.getByLabel(/^password/i).fill(account.password);
      await page.getByRole('button', { name: 'Sign In' }).click();

      if (expectedPath) {
        await expect(page).toHaveURL(new RegExp(`${expectedPath}$`));
      }
      return account;
    };

    await use(loginFn);
  },

  apiLoginToken: async ({ request }, use) => {
    const tokenFn = async (accountKey) => {
      const account = typeof accountKey === 'string' ? E2E_ACCOUNTS[accountKey] : accountKey;
      const res = await request.post(`${E2E_API_BASE}/auth/login`, {
        data: { email: account.email, password: account.password },
      });
      expect(res.status()).toBe(200);
      const json = await res.json();
      expect(json.token).toBeTruthy();
      return json.token;
    };

    await use(tokenFn);
  },
});

export { expect };
