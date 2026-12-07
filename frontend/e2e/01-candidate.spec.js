import { test, expect } from './fixtures/authFixtures.js';

test('Candidate full workflow: registration, login, profile setup, recommended jobs, apply, applications, and logout', async ({
  page,
}) => {
  const uniqueEmail = `e2e.candidate.${Date.now()}@taskmatch.test`;
  const candidatePass = process.env.E2E_TEST_PASSWORD || 'TaskMatchE2E#2026';

  // 1. Open public landing page
  await page.goto('/');
  await expect(page.getByRole('heading', { name: /intelligent workforce management/i })).toBeVisible();

  // 2. Navigate to registration
  await page.getByRole('link', { name: 'Get Started' }).first().click();
  await expect(page).toHaveURL(/\/register$/);

  // 3. Register a candidate through real backend
  await page.getByLabel(/email address/i).fill(uniqueEmail);
  await page.getByLabel(/^password/i).fill(candidatePass);
  await page.getByLabel(/account role/i).selectOption('CANDIDATE');
  await page.getByRole('button', { name: 'Create Account' }).click();

  await expect(page.getByRole('status')).toContainText('Registration Successful!');
  await page.getByRole('button', { name: 'Proceed to Sign In' }).click();
  await expect(page).toHaveURL(/\/login$/);

  // 4. Login via real backend
  await page.getByLabel(/email address/i).fill(uniqueEmail);
  await page.getByLabel(/^password/i).fill(candidatePass);
  await page.getByRole('button', { name: 'Sign In' }).click();
  await expect(page).toHaveURL(/\/candidate$/);

  // 5. Verify Candidate Dashboard & set up Profile + Skills
  await expect(page.getByRole('heading', { name: 'Candidate Dashboard' })).toBeVisible();
  await expect(page.getByRole('banner').getByText(uniqueEmail)).toBeVisible();

  await page.getByRole('link', { name: 'Profile', exact: true }).click();
  await expect(page).toHaveURL(/\/profile$/);

  await page.getByRole('button', { name: 'Initialize Profile Now' }).click();
  await expect(page.getByRole('status')).toContainText('Profile created successfully!');

  // Basic Info
  const editButtons = page.getByRole('button', { name: 'Edit' });
  await editButtons.nth(0).click();
  await page.getByLabel(/phone number/i).fill('9876512345');
  await page.getByLabel(/location \/ city/i).selectOption('Bengaluru');
  await page.getByRole('button', { name: 'Save Basic Details' }).click();
  await expect(page.getByRole('status')).toContainText('Basic profile details updated successfully.');

  // Professional Info
  await page.getByRole('button', { name: 'Edit' }).nth(1).click();
  await page.getByLabel(/current \/ target role title/i).fill('Java Backend Engineer');
  await page.getByLabel(/years of experience/i).fill('4');
  await page.getByRole('button', { name: /save/i }).click();
  await expect(page.getByRole('status')).toContainText('Professional experience details updated successfully.');

  // Add Java skill
  await page.getByRole('button', { name: '+ Add Skill' }).click();
  const skillSelect = page.getByLabel(/^skill/i);
  const javaOption = await skillSelect.locator('option', { hasText: /^Java$/ }).getAttribute('value');
  await skillSelect.selectOption(javaOption);
  await page.getByLabel(/proficiency level/i).selectOption('5');
  await page.getByRole('button', { name: 'Add Skill', exact: true }).click();
  await expect(page.getByRole('status')).toContainText('Skill added successfully.');

  // 6 & 7. Open Recommended Jobs & verify assessed + insufficient-requirements presentation
  await page.getByRole('navigation').getByRole('link', { name: 'Recommended Jobs' }).click();
  await expect(page).toHaveURL(/\/jobs\/recommended$/);

  await expect(page.getByText('Senior Java Spring Boot Engineer')).toBeVisible();
  await expect(page.getByText(/Match: \d+\.\d%/)).toBeVisible();
  await expect(page.getByText('Night Shift Dispatch Courier')).toBeVisible();
  await expect(page.getByText('Not enough information to calculate a match')).toBeVisible();

  // 8. Open job details and apply
  await page.getByRole('link', { name: 'Senior Java Spring Boot Engineer' }).click();
  await expect(page).toHaveURL(/\/jobs\/\d+$/);

  page.once('dialog', (dialog) => dialog.accept());
  await page.getByRole('button', { name: 'Apply for this Position' }).click();
  await expect(page.getByRole('status')).toContainText('Your application was submitted successfully!');

  // 9. Open My Applications and verify persistence
  await page.getByRole('navigation').getByRole('link', { name: 'My Applications' }).click();
  await expect(page).toHaveURL(/\/applications$/);
  await expect(page.getByText('Senior Java Spring Boot Engineer')).toBeVisible();
  await expect(page.getByText('Applied', { exact: true }).first()).toBeVisible();

  await page.reload();
  await expect(page.getByText('Senior Java Spring Boot Engineer')).toBeVisible();

  // 10. Logout and verify protected-route enforcement
  await page.getByRole('button', { name: 'Sign out of platform' }).click();
  await expect(page).toHaveURL(/\/login$/);

  await page.goto('/candidate');
  await expect(page).toHaveURL(/\/login$/);
});
