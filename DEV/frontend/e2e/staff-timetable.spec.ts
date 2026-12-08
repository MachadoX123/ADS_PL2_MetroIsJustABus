import { randomUUID } from 'node:crypto';
import { expect, test } from '@playwright/test';

test('timetable_staffUpdatesTripAndResolvesRouteConflict_updatesPublicService', async ({ page, request, browser, baseURL }) => {
  const suffix = randomUUID().slice(0, 8);
  const lineName = `RF049 line ${suffix}`;
  const first = `RF049 first ${suffix}`;
  const last = `RF049 last ${suffix}`;
  const scheduleName = `RF049 Monday ${suffix}`;
  const tripNumber = `RF049-${suffix}`;
  const stopIds: string[] = [];
  let lineId: string | undefined;

  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill('staff@metroisjustabus.pt');
  await page.getByLabel(/^Password/i).fill('staff@metroisjustabus.pt');
  await page.getByTestId('login-submit-button').click();
  await expect(page.getByTestId('staff-dashboard')).toBeVisible();
  const token = await page.evaluate(() => JSON.parse(localStorage.getItem('auth-storage') || 'null')?.state?.token as string);
  expect(token).toBeTruthy();
  const headers = { Authorization: `Bearer ${token}` };

  try {
    for (const name of [first, last]) {
      const response = await request.post('/api/v1/staff/stops', { headers, data: { name, latitude: 38.72, longitude: -9.15 } });
      expect(response.status()).toBe(201);
      stopIds.push((await response.json()).id as string);
    }
    const lineResponse = await request.post('/api/v1/staff/lines', { headers, data: { name: lineName, stopIds } });
    expect(lineResponse.status()).toBe(201);
    ({ id: lineId } = await lineResponse.json() as { id: string });

    await page.getByRole('link', { name: /Network & Schedules/ }).click();
    await page.getByRole('link', { name: 'Manage schedules and trips' }).click();
    await page.getByLabel('Line', { exact: true }).selectOption({ label: lineName });
    await page.getByLabel('Schedule name').fill(scheduleName);
    const [savedSchedule] = await Promise.all([
      page.waitForResponse((response) =>
        new URL(response.url()).pathname === `/api/v1/staff/lines/${lineId}/schedules`
          && response.request().method() === 'POST'),
      page.getByRole('button', { name: 'Create schedule' }).click(),
    ]);
    expect(savedSchedule.status()).toBe(201);
    const { id: scheduleId } = await savedSchedule.json() as { id: string };

    await page.getByLabel('Trip number').fill(tripNumber);
    await page.getByLabel('Total capacity').fill('42');
    for (const name of [first, last]) {
      await page.getByLabel('Stop to add').selectOption({ label: name });
      await page.getByRole('button', { name: 'Add stop' }).click();
    }
    await page.getByLabel(`Passing time at ${first}`).fill('08:00');
    await page.getByLabel(`Passing time at ${last}`).fill('08:10');
    await page.getByRole('button', { name: 'Create trip' }).click();
    await expect(page.getByRole('heading', { name: 'Planned trip details' })).toBeVisible();

    await page.getByLabel(`Passing time at ${first}`).fill('08:05');
    await page.getByRole('button', { name: 'Save trip' }).click();
    await expect(page.getByText('Trip saved.')).toBeVisible();
    await page.getByLabel('Total capacity').fill('19');
    await page.getByRole('button', { name: 'Save capacity' }).click();
    await expect(page.getByText('Capacity saved.')).toBeVisible();

    const publicPath = `/lines/${lineId}/schedules/${scheduleId}`;
    const guest = await browser.newPage({ baseURL });
    try {
      await guest.goto(publicPath);
      const publicTripHeading = guest.getByRole('heading', { name: new RegExp(tripNumber) });
      await expect(publicTripHeading).toBeVisible();
      await expect(guest.getByText('08:05:00', { exact: true })).toBeVisible();
      await expect(guest.getByText('Capacity: 19 passengers', { exact: true })).toBeVisible();

      await page.getByRole('link', { name: 'Network management' }).click();
      await page.getByRole('button', { name: `${lineName} Active`, exact: true }).click();
      await page.getByRole('button', { name: `Move ${last} up` }).click();
      await page.getByRole('button', { name: 'Save route' }).click();

      const [tripTab] = await Promise.all([
        page.context().waitForEvent('page'),
        page.getByRole('link', { name: `Trip ${tripNumber}`, exact: true }).click(),
      ]);
      try {
        await expect(tripTab.getByLabel('Trip number')).toHaveValue(tripNumber);
        await tripTab.getByLabel('Active trip').uncheck();
        await tripTab.getByRole('button', { name: 'Save trip' }).click();
        await expect(tripTab.getByText('Trip saved.')).toBeVisible();
        await expect(tripTab.getByLabel('Planned trip', { exact: true }).locator('option:checked'))
          .toHaveText(`${tripNumber} (inactive)`);
      } finally {
        await tripTab.close();
      }

      await page.getByRole('button', { name: 'Save route' }).click();
      await expect(page.getByText('Route saved.')).toBeVisible();
      await guest.reload();
      await expect(publicTripHeading).toHaveCount(0);
      const publicSchedule = await request.get(`/api/v1${publicPath}`);
      expect(publicSchedule.ok()).toBe(true);
      expect((await publicSchedule.json()).plannedTrips).toEqual([]);
    } finally {
      await guest.close();
    }
  } finally {
    if (lineId) {
      await request.patch(`/api/v1/staff/lines/${lineId}`, { headers, data: { isActive: false } });
    }
    await Promise.all(stopIds.map((id) =>
      request.patch(`/api/v1/staff/stops/${id}`, { headers, data: { isActive: false } })));
  }
});
