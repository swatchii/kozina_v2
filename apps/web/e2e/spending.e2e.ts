import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

test('meal-linked groceries and actual purchase update the household budget', async ({
  page,
  request,
}, testInfo) => {
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  const email = `combined-e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.test`,
    password = 'local-test-correct-horse-42';
  const registration = await request.post('/api/v1/auth/register', {
    data: { email, password, displayName: 'Test spending household', locale: 'en' },
  });
  expect(registration.status()).toBe(201);
  const account = await registration.json();
  const headers = { Authorization: `Bearer ${account.accessToken}` };
  const households = await (await request.get('/api/v1/households', { headers })).json();
  const household = households[0].id;
  const context = await (await request.get('/api/v1/spending-context', { headers })).json();
  const today = context.today;
  const b = await request.post(`/api/v1/households/${household}/budgets`, {
    headers,
    data: { amountCentimes: 100000, startsOn: today, endsOn: today, reservePercent: 8 },
  });
  expect(b.status()).toBe(201);
  const budget = await b.json();
  const p = await request.post(`/api/v1/households/${household}/plans`, {
    headers,
    data: {
      name: 'SYNTHETIC TEST · meals and portions',
      startsOn: today,
      endsOn: today,
      slots: ['LUNCH', 'DINNER'],
      servings: 2,
      maxCookMinutes: 90,
    },
  });
  expect(p.status(), 'Load e2e/fixtures/prices.sql into the disposable test database first.').toBe(
    201,
  );
  const plan = await p.json();
  await page.addInitScript(() => localStorage.setItem('kouzina.locale', 'en'));
  await page.goto('/auth/login');
  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.locator('button[type=submit]').click();
  await expect(page).toHaveURL(/app\/dashboard/);
  await page.goto('/app/groceries');
  await page.locator('#grocery-plan').selectOption(String(plan.id));
  await page.getByRole('button', { name: 'Open my meal basket' }).click();
  const basket = page.getByTestId('linked-grocery-basket');
  await expect(basket).toBeVisible();
  await expect(basket).toContainText('1 days · 2 home meals · 4 total portions');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(
    true,
  );
  await page.screenshot({
    path: testInfo.outputPath('meal-linked-groceries.png'),
    fullPage: false,
  });
  await basket.getByRole('link', { name: 'Change meals and portions' }).click();
  await expect(page).toHaveURL(new RegExp(`planner\\?planId=${plan.id}`));
  const changed = page.waitForResponse(
    (r) =>
      r.request().method() === 'PATCH' &&
      r.url().includes(`/plans/${plan.id}/meals/`) &&
      r.status() === 200,
  );
  await page.getByTestId('increase-meal-servings').first().click();
  await changed;
  await page.goto('/app/groceries');
  await page.locator('#grocery-plan').selectOption(String(plan.id));
  await page.getByRole('button', { name: 'Open my meal basket' }).click();
  await expect(basket).toContainText('1 days · 2 home meals · 5 total portions');
  await basket.getByRole('link', { name: 'Record purchases / manage shopping' }).click();
  await expect(page).toHaveURL(new RegExp(`shopping\\?planId=${plan.id}`));
  await page.getByRole('button', { name: 'Record a purchase', exact: true }).first().click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toBeVisible();
  await expect(dialog.getByLabel('Purchase date', { exact: true })).toHaveValue(today);
  await dialog.getByLabel('Total actually paid (MAD)').fill('12.34');
  await dialog.getByLabel(/Quantity actually bought/).fill('0.001');
  const a11y = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze();
  expect(a11y.violations).toEqual([]);
  await page.screenshot({ path: testInfo.outputPath('actual-purchase-dialog.png') });
  await dialog.getByRole('button', { name: 'Save purchase', exact: true }).click();
  await expect(dialog).not.toBeVisible();
  const summary = await (
    await request.get(`/api/v1/budgets/${budget.id}/summary`, { headers })
  ).json();
  expect(summary.spent).toBe(1234);
  expect(summary.remaining).toBe(98766);
  const receiptList = await (
    await request.get(`/api/v1/plans/${plan.id}/shopping-list`, { headers })
  ).json();
  expect(receiptList.purchases.length).toBe(1);
  await page.getByRole('button', { name: 'Correct: void this entry', exact: true }).click();
  await expect(
    page.getByRole('button', { name: 'Correct: void this entry', exact: true }),
  ).toHaveCount(0);
  const corrected = await (
    await request.get(`/api/v1/budgets/${budget.id}/summary`, { headers })
  ).json();
  expect(corrected.spent).toBe(0);
  expect(errors).toEqual([]);
});
