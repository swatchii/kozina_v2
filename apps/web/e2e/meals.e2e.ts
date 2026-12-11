import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

test('budget comparison, recipe instructions and in-app sandbox checkout', async ({
  page,
  request,
}, testInfo) => {
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  const email = `meal-e2e-${Date.now()}-${Math.random().toString(36).slice(2)}@example.test`;
  const password = 'local-test-correct-horse-42';
  const registration = await request.post('/api/v1/auth/register', {
    data: { email, password, displayName: 'Test Meal Cook', locale: 'en' },
  });
  expect(registration.status()).toBe(201);
  await page.addInitScript(() => localStorage.setItem('kouzina.locale', 'en'));
  await page.goto('/auth/login');
  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.locator('button[type=submit]').click();
  await expect(page).toHaveURL(/app\/dashboard/);
  await page.goto('/app/meals');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Good food. Your budget.');
  await page.getByLabel('Total budget (MAD)', { exact: true }).fill('0.01');
  await page.getByRole('button', { name: 'Find my best meals' }).click();
  await expect(page.getByText('No option meets every requirement.', { exact: true })).toBeVisible();
  await page.getByLabel('Total budget (MAD)', { exact: true }).fill('150');
  const compared = page.waitForResponse(
    (r) => r.url().endsWith('/meals/recommendations') && r.status() === 200,
  );
  await page.getByRole('button', { name: 'Find my best meals' }).click();
  const comparison = await (await compared).json();
  expect(comparison.sandbox).toBe(true);
  expect(comparison.recommendations.length).toBeGreaterThan(0);
  for (const meal of comparison.recommendations)
    for (const o of meal.options) {
      expect(o.totalCentimes).toBeLessThanOrEqual(15000);
      expect(o.totalCentimes).toBe(o.subtotalCentimes + o.deliveryCentimes + o.serviceCentimes);
      expect(o.readyMinutes).toBeLessThanOrEqual(120);
      expect(o.distanceKm).toBeLessThanOrEqual(8);
    }
  const first = page.getByTestId('meal-recommendation').first();
  await expect(first).toBeVisible();
  await page.getByRole('button', { name: 'Browse recipe instructions' }).first().click();
  await expect(page.getByTestId('meal-instructions').getByRole('listitem').first()).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(
    true,
  );
  const a11y = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze();
  expect(a11y.violations).toEqual([]);
  await page.screenshot({
    path: `test-results/meals-${testInfo.project.name}.png`,
    fullPage: false,
  });
  await first.getByRole('button', { name: 'Review test order' }).first().click();
  const checkout = page.getByTestId('meal-checkout');
  await expect(checkout).toBeVisible();
  await expect(checkout.getByText('Sandbox · no real charge', { exact: true })).toBeVisible();
  await checkout.getByLabel('Test payment result').selectOption('DECLINE');
  await checkout.getByRole('button', { name: 'Confirm test payment' }).click();
  await expect(page.getByTestId('meal-receipt')).toContainText('Test payment declined');
  await first.getByRole('button', { name: 'Review test order' }).first().click();
  await checkout.getByLabel('Test payment result').selectOption('APPROVE');
  const paid = page.waitForResponse(
    (r) => r.url().endsWith('/meals/checkout') && r.status() === 200,
  );
  await checkout.getByRole('button', { name: 'Confirm test payment' }).click();
  const receipt = await (await paid).json();
  await expect(page.getByTestId('meal-receipt')).toContainText('Test payment approved');
  expect(receipt.sandbox).toBe(true);
  expect(receipt.totalCentimes).toBeGreaterThan(1);
  await page.reload();
  await expect(page.getByText(receipt.id, { exact: true })).toBeVisible();
  const menu = page.locator('button[aria-controls="mobile-menu"]');
  if (await menu.isVisible()) await menu.click();
  await page.getByRole('button', { name: 'العربية', exact: true }).click();
  if (await menu.isVisible()) await menu.click();
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(
    true,
  );
  expect(errors).toEqual([]);
});
