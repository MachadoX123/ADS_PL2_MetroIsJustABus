import { randomUUID } from 'node:crypto';
import { expect, test, type Page } from '@playwright/test';

async function createStop(page: Page, name: string) {
  await page.getByRole('button', { name: 'New stop' }).click();
  await page.getByLabel('Stop name').fill(name);
  await page.getByLabel('Latitude').fill('38.72');
  await page.getByLabel('Longitude').fill('-9.15');
  const [response] = await Promise.all([
    page.waitForResponse((response) =>
      new URL(response.url()).pathname === '/api/v1/staff/stops' && response.request().method() === 'POST'),
    page.getByRole('button', { name: 'Create stop' }).click(),
  ]);
  expect(response.status()).toBe(201);
  await expect(page.getByRole('button', { name: `${name} Active`, exact: true })).toBeVisible();
  const { id } = await response.json() as { id: string };
  return id;
}

test('network_staffSavesRoute_passengerSeesUpdatedOrder', async ({ page, browser, request, baseURL }) => {
  const suffix = randomUUID().slice(0, 8);
  const lineName = `RF048 line ${suffix}`;
  const firstName = `RF048 first ${suffix}`;
  const secondName = `RF048 second ${suffix}`;
  const createdStops: string[] = [];
  let lineId: string | undefined;

  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill('staff@metroisjustabus.pt');
  await page.getByLabel(/^Password/i).fill('staff@metroisjustabus.pt');
  await page.getByTestId('login-submit-button').click();
  await page.getByRole('link', { name: /Network & Schedules/ }).click();
  await expect(page.getByRole('heading', { name: 'Network management' })).toBeVisible();
  const token = await page.evaluate(() => {
    const saved = localStorage.getItem('auth-storage');
    return saved ? JSON.parse(saved)?.state?.token as string | undefined : undefined;
  });
  expect(token).toBeTruthy();
  const headers = { Authorization: `Bearer ${token}` };

  try {
    await page.getByRole('button', { name: 'Stops', exact: true }).click();
    createdStops.push(await createStop(page, firstName));
    createdStops.push(await createStop(page, secondName));

    await page.getByRole('button', { name: 'Lines', exact: true }).click();
    await page.getByLabel('Line name').fill(lineName);
    for (const name of [firstName, secondName]) {
      await page.getByLabel('Stop to add').selectOption({ label: name });
      await page.getByRole('button', { name: 'Add stop' }).click();
    }

    const [response] = await Promise.all([
      page.waitForResponse((response) =>
        new URL(response.url()).pathname === '/api/v1/staff/lines' && response.request().method() === 'POST'),
      page.getByRole('button', { name: 'Create line' }).click(),
    ]);
    expect(response.status()).toBe(201);
    ({ id: lineId } = await response.json() as { id: string });
    await expect(page.getByRole('heading', { name: 'Route order' })).toBeVisible();
    await page.getByRole('button', { name: `Move ${secondName} up` }).click();
    await page.getByRole('button', { name: 'Save route' }).click();
    await expect(page.getByText('Route saved.')).toBeVisible();

    const passenger = await browser.newPage({ baseURL });
    try {
      await passenger.goto(`/lines/${lineId}`);
      await expect(passenger.getByRole('heading', { name: lineName })).toBeVisible();
      await expect(passenger.getByRole('heading', { level: 3, name: new RegExp(suffix) }))
        .toHaveText([secondName, firstName]);
    } finally {
      await passenger.close();
    }

    await page.getByRole('button', { name: 'Stops', exact: true }).click();
    await page.getByRole('button', { name: `${firstName} Active`, exact: true }).click();
    await page.getByLabel('Active stop').uncheck();
    await page.getByRole('button', { name: 'Save stop' }).click();
    await expect(page.getByRole('alert')).toHaveText('Remove this stop from its active lines before deactivating it.');

    await page.getByRole('button', { name: 'Lines', exact: true }).click();
    await page.getByLabel('Active line').uncheck();
    await page.getByRole('button', { name: 'Save line' }).click();
    await expect(page.getByRole('button', { name: `${lineName} Inactive`, exact: true })).toBeVisible();
    expect((await request.get(`/api/v1/lines/${lineId}`)).status()).toBe(404);
  } finally {
    if (lineId) {
      await request.patch(`/api/v1/staff/lines/${lineId}`, { headers, data: { isActive: false } });
    }
    await Promise.all(createdStops.map((id) =>
      request.patch(`/api/v1/staff/stops/${id}`, { headers, data: { isActive: false } })));
  }
});
