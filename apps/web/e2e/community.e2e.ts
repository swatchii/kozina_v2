import { test, expect, Page, APIRequestContext } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const password = 'local-test-correct-horse-42';
async function account(request: APIRequestContext, suffix: string) {
  const email = `e2e-${Date.now()}-${Math.random().toString(36).slice(2, 8)}-${suffix}@example.test`;
  const response = await request.post('/api/v1/auth/register', {
    data: { email, password, displayName: 'Test Cook', locale: 'en' },
  });
  expect(response.status()).toBe(201);
  return { email, ...(await response.json()) };
}
async function login(page: Page, email: string) {
  await page.addInitScript(() => localStorage.setItem('kouzina.locale', 'en'));
  await page.goto('/auth/login');
  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill(password);
  await page.locator('button[type=submit]').click();
  await expect(page).toHaveURL(/\/app\/dashboard/);
  await expect(
    page.getByRole('heading', { name: 'Make room for good food.', exact: true }),
  ).toBeVisible();
}
async function noOverflow(page: Page) {
  expect(
    await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1),
  ).toBe(true);
}

test('landing is accessible, responsive and installable', async ({
  page,
  request,
  context,
}, testInfo) => {
  await page.addInitScript(() => localStorage.setItem('kouzina.locale', 'en'));
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toContainText('Eat well');
  await expect(page.locator('.btn-primary').first()).toHaveCSS(
    'background-color',
    'rgb(44, 107, 75)',
  );
  await noOverflow(page);
  await expect(page.locator('.rise').first()).toHaveCSS('opacity', '1');
  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa'])
    .analyze();
  expect(results.violations).toEqual([]);
  const manifest = await (await request.get('/manifest.webmanifest')).json();
  expect(manifest.display).toBe('standalone');
  expect((await request.get('/icons/icon-512.png')).ok()).toBe(true);
  const config = await (await request.get('/ngsw.json')).json();
  expect(config.dataGroups).toEqual([]);
  const response = await request.get('/');
  expect(response.headers()['content-security-policy']).toContain("frame-ancestors 'none'");
  await page.screenshot({ path: testInfo.outputPath('landing.png'), fullPage: true });
  await expect
    .poll(
      async () =>
        page.evaluate(async () =>
          Boolean((await navigator.serviceWorker.getRegistration())?.active),
        ),
      { timeout: 45_000 },
    )
    .toBe(true);
  await context.setOffline(true);
  await page.reload();
  await expect(page.getByRole('heading', { level: 1 })).toContainText('Eat well');
  await context.setOffline(false);
});

test('two cooks can publish, try and update one cost report', async ({
  page,
  request,
}, testInfo) => {
  const author = await account(request, 'author');
  const cook = await account(request, 'cook');
  const recipeTitle = 'Lentil bowl ' + Date.now();
  await login(page, author.email);
  await noOverflow(page);
  const dashboardA11y = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa'])
    .analyze();
  expect(dashboardA11y.violations).toEqual([]);
  await page.evaluate(() => {
    (document.activeElement as HTMLElement)?.blur();
    window.scrollTo(0, 0);
  });
  await page.screenshot({ path: testInfo.outputPath('dashboard.png'), fullPage: true });
  await page.goto('/app/challenges/new');
  await page.locator('#recipe-title').fill(recipeTitle);
  await page
    .locator('#recipe-description')
    .fill('A simple family dinner with lentils and vegetables.');
  await page.locator('#recipe-cost').fill('36.50');
  await page.locator('#recipe-ingredients').fill('200 g lentils\n2 tomatoes\n1 onion');
  await page.locator('#recipe-steps').fill('Rinse the lentils.\nSimmer everything for 30 minutes.');
  await page.locator('#recipe-video').fill('https://youtu.be/example');
  await page.getByRole('button', { name: 'Publish recipe' }).click();
  await expect(page).toHaveURL(/\/app\/challenges\/\d+$/);
  const url = page.url();
  const id = Number(url.split('/').pop());
  await expect(page.getByText('Authors cannot rate', { exact: false })).toBeVisible();
  const headers = { Authorization: `Bearer ${cook.accessToken}` };
  expect((await request.delete(`/api/v1/challenges/${id}`, { headers })).status()).toBe(403);
  expect(
    (
      await request.put(`/api/v1/challenges/${id}/trial`, {
        headers,
        data: { rating: 9, costCentimes: -1, servings: 0, note: 'invalid' },
      })
    ).status(),
  ).toBe(400);
  await page.evaluate(() => sessionStorage.clear());
  await login(page, cook.email);
  await page.goto(url);
  await page.locator('#trial-cost').fill('32.40');
  await page.locator('#trial-servings').fill('4');
  await page
    .locator('#trial-note')
    .fill('Good texture. This was my total cost in Casablanca today.');
  await page.getByRole('button', { name: 'Save my cooking report' }).click();
  await expect(page.getByRole('status')).toContainText('Your report is saved');
  await page.locator('#trial-cost').fill('34.00');
  await page.getByRole('button', { name: 'Save my cooking report' }).click();
  await expect
    .poll(
      async () =>
        (await (await request.get(`/api/v1/challenges/${id}`, { headers })).json()).challenge
          .averageCostPerServingCentimes,
    )
    .toBe(850);
  const detail = await (await request.get(`/api/v1/challenges/${id}`, { headers })).json();
  expect(detail.challenge.trialCount).toBe(1);
  await noOverflow(page);
  const a11y = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze();
  expect(a11y.violations).toEqual([]);
  await expect(page.getByText('NaN MAD', { exact: false })).toHaveCount(0);
  await page.evaluate(() => {
    (document.activeElement as HTMLElement)?.blur();
    window.scrollTo(0, 0);
  });
  await page.screenshot({ path: testInfo.outputPath('challenge.png'), fullPage: true });
  await page.screenshot({ path: testInfo.outputPath('challenge-viewport.png') });
  await page.goto('/app/challenges');
  await page.locator('#challenge-search').fill(recipeTitle);
  await expect(page.getByRole('heading', { name: recipeTitle, exact: true })).toBeVisible();
  const menu = page.locator('button[aria-controls="mobile-menu"]');
  if (await menu.isVisible()) await menu.click();
  await page.getByRole('button', { name: 'العربية', exact: true }).click();
  if (await menu.isVisible()) await menu.click();
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await noOverflow(page);
  await page.screenshot({ path: testInfo.outputPath('community-rtl.png'), fullPage: true });
});
