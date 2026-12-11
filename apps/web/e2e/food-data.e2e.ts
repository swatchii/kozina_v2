import { test, expect } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

// Playwright cannot route fetches owned by a service worker. Keep public-provider fixtures deterministic.
// Other e2e files continue to exercise the real PWA service worker and offline shell.
test.use({ serviceWorkers: 'block' });

test('free food lookup shows source, nutrition and Moroccan price coverage on mobile and web', async ({
  page,
  request,
}, testInfo) => {
  const email = `food-test-${Date.now()}-${Math.random().toString(36).slice(2)}@example.test`;
  const password = 'local-test-correct-horse-42';
  const registration = await request.post('/api/v1/auth/register', {
    data: { email, password, displayName: 'Food API Test', locale: 'en' },
  });
  expect(registration.status()).toBe(201);
  const source = {
    name: 'Open Food Facts',
    url: 'https://world.openfoodfacts.org/product/6111234567892',
    license: 'ODbL-1.0',
    licenseUrl: 'https://opendatacommons.org/licenses/odbl/1-0/',
    environment: 'staging',
  };
  let noPrices = false;
  // Explicit synthetic browser fixtures: no writes to public providers or import into Kouzina's price catalogue.
  await page.route('**/api/v1/food-data/products/**', async (route) => {
    const prices = route.request().url().includes('/prices');
    const data = prices
      ? {
          barcode: '6111234567892',
          countryCode: 'MA',
          currency: 'MAD',
          observations: noPrices
            ? []
            : [
                {
                  id: 123,
                  amountCentimes: 1234,
                  currency: 'MAD',
                  pricePer: 'UNIT',
                  observedOn: '2026-12-10',
                  olderThan30Days: false,
                  discounted: true,
                  discountType: 'LOYALTY_PROGRAM',
                  store: 'SYNTHETIC TEST SHOP',
                  city: 'Casablanca',
                  countryCode: 'MA',
                  sourceUrl: 'https://prices.openfoodfacts.org/api/v1/prices/123',
                },
              ],
        }
      : {
          barcode: '6111234567892',
          name: 'SYNTHETIC TEST · oats',
          brands: 'TEST',
          quantity: '500 g',
          ingredients: 'TEST oats',
          allergens: ['en:gluten'],
          traces: [],
          nutrition: {
            basis: '100g',
            preparation: 'as_sold',
            nutrients: [{ code: 'proteins', value: 12.5, unit: 'g', modifier: '' }],
          },
        };
    await route.fulfill({
      json: {
        status: 'AVAILABLE',
        source: prices ? { ...source, name: 'Open Prices · Open Food Facts' } : source,
        data,
        fetchedAt: '2026-12-11T12:00:00Z',
        cached: false,
      },
    });
  });
  const errors: string[] = [];
  page.on('pageerror', (e) => errors.push(e.message));
  await page.addInitScript(() => localStorage.setItem('kouzina.locale', 'en'));
  await page.goto('/auth/login');
  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.locator('button[type=submit]').click();
  await expect(page).toHaveURL(/app\/dashboard/);
  await page.goto('/app/catalog');
  const lookup = page.getByTestId('food-lookup');
  await lookup.getByLabel('Product barcode').fill('6111234567892');
  await lookup.getByRole('button', { name: 'Look up product' }).click();
  await expect(lookup.getByTestId('food-product')).toContainText('SYNTHETIC TEST · oats');
  await expect(lookup.getByTestId('food-product')).toContainText('12.5 g');
  await expect(lookup.getByTestId('food-prices')).toContainText('MAD');
  await expect(lookup.getByTestId('food-prices')).toContainText('Casablanca');
  await expect(lookup).toContainText('ODbL-1.0');
  await expect(lookup).toContainText('Test environment data');
  expect(
    (await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze())
      .violations,
  ).toEqual([]);
  await lookup.scrollIntoViewIfNeeded();
  await page.screenshot({ path: testInfo.outputPath('free-food-data.png'), fullPage: true });
  noPrices = true;
  await lookup.getByRole('button', { name: 'Look up product' }).click();
  await expect(lookup).toContainText('No recent Moroccan MAD price observations');
  const menu = page.locator('button[aria-controls="mobile-menu"]');
  if (await menu.isVisible()) await menu.click();
  await page
    .getByRole('button', { name: 'العربية', exact: true })
    .filter({ visible: true })
    .first()
    .click();
  if (await menu.isVisible()) await menu.click();
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await expect(lookup).toContainText('أسعار مرصودة في المغرب');
  await expect(lookup.getByTestId('food-product')).toContainText('SYNTHETIC TEST · oats');
  await expect(lookup).toContainText('لا توجد أسعار مغربية حديثة');
  await page.screenshot({ path: testInfo.outputPath('free-food-data-rtl.png'), fullPage: true });
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(
    true,
  );
  expect(errors).toEqual([]);
});
