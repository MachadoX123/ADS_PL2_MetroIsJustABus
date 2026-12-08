import { randomUUID } from 'node:crypto';
import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

const password = 'Passenger123!';

async function login(request: APIRequestContext, email: string, password: string) {
  const response = await request.post('/api/v1/auth/login', { data: { email, password } });
  expect(response.status()).toBe(200);
  const { token } = await response.json() as { token: string };
  return { Authorization: `Bearer ${token}` };
}

async function passenger(request: APIRequestContext) {
  const email = `rf053-${randomUUID()}@example.com`;
  const response = await request.post('/api/v1/auth/register', {
    data: { email, password, name: 'RF053 passenger' },
  });
  expect(response.status()).toBe(201);
  return { email, headers: await login(request, email, password) };
}

async function subscribe(request: APIRequestContext, headers: Record<string, string>, targetType: string, targetId: string) {
  const response = await request.post('/api/v1/subscriptions', { headers, data: { targetType, targetId } });
  expect(response.status()).toBe(201);
}

async function signInPage(page: Page, email: string) {
  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill(email);
  await page.getByLabel(/^Password/i).fill(password);
  await page.getByTestId('login-submit-button').click();
  await expect(page).toHaveURL('/dashboard');
}

test('staffChanges_affectedPassengersSeeUpdatedTimetableAndInbox', async ({ request, page }) => {
  test.setTimeout(60_000);
  const headers = await login(request, 'staff@metroisjustabus.pt', 'staff@metroisjustabus.pt');
  const label = `RF053 ${randomUUID().slice(0, 8)}`;
  const stop = await request.post('/api/v1/staff/stops', {
    headers, data: { name: label, latitude: 38.72, longitude: -9.15 },
  });
  expect(stop.status()).toBe(201);
  const { id: stopId } = await stop.json() as { id: string };
  const createLine = async (name: string, stopIds: string[]) => {
    const response = await request.post('/api/v1/staff/lines', { headers, data: { name, stopIds } });
    expect(response.status()).toBe(201);
    return (await response.json() as { id: string }).id;
  };
  const lineId = await createLine(label, [stopId]);
  const otherLineId = await createLine(`Other ${label}`, []);
  const schedules = `/api/v1/staff/lines/${lineId}/schedules`;
  const schedule = await request.post(schedules, {
    headers, data: { name: label, dayOfWeek: 'MONDAY', operationalCondition: 'NORMAL' },
  });
  expect(schedule.status()).toBe(201);
  const { id: scheduleId } = await schedule.json() as { id: string };
  const trip = await request.post(`${schedules}/${scheduleId}/planned-trips`, {
    headers, data: { tripNumber: label, direction: 'OUTBOUND', capacity: 40,
      stopTimes: [{ stopId, expectedTime: '08:00' }] },
  });
  expect(trip.status()).toBe(201);
  const { id: tripId } = await trip.json() as { id: string };

  const eligible = await passenger(request);
  const optedOut = await passenger(request);
  const unrelated = await passenger(request);
  await subscribe(request, eligible.headers, 'TRIP', tripId);
  await subscribe(request, eligible.headers, 'STOP', stopId);
  const preference = await request.put('/api/v1/notifications/preferences', {
    headers: optedOut.headers, data: { channels: ['IN_APP'], eventTypes: ['OCCUPANCY_ALERT'] },
  });
  expect(preference.status()).toBe(200);
  await subscribe(request, optedOut.headers, 'LINE', lineId);
  await subscribe(request, unrelated.headers, 'LINE', otherLineId);

  await signInPage(page, eligible.email);
  await page.goto(`/lines/${lineId}/schedules/${scheduleId}`);
  await expect(page.getByText('08:00:00', { exact: true })).toBeVisible();

  const change = await request.patch(`${schedules}/${scheduleId}/planned-trips/${tripId}`, {
    headers, data: { tripNumber: `Revised ${label}`, stopTimes: [{ stopId, expectedTime: '08:05' }] },
  });
  expect(change.status()).toBe(200);
  await page.evaluate(() => window.dispatchEvent(new Event('visibilitychange')));
  await expect(page.getByText('08:05:00', { exact: true })).toBeVisible();

  const disruption = await request.post('/api/v1/disruptions', {
    headers, data: { type: 'DELAY', scopeType: 'TRIPS', plannedTripId: tripId, message: `Delay ${label}` },
  });
  expect(disruption.status()).toBe(201);
  const { id: disruptionId } = await disruption.json() as { id: string };
  const disruptionPath = `/api/v1/disruptions/${disruptionId}`;
  expect((await request.patch(disruptionPath, { headers, data: { message: `Updated delay ${label}` } })).status()).toBe(200);
  expect((await request.post(`${disruptionPath}/resolve`, { headers })).status()).toBe(200);

  async function inbox(auth: Record<string, string>) {
    const response = await request.get('/api/v1/notifications', { headers: auth });
    expect(response.status()).toBe(200);
    return await response.json() as { eventType: string; body: string }[];
  }
  await expect.poll(async () => {
    const messages = await inbox(eligible.headers);
    return messages.filter((row) => row.body.includes(`Revised ${label}`)
      || row.body.includes(`delay ${label}`) || row.body.includes(`Delay ${label}`))
      .map((row) => row.eventType).sort();
  }, { timeout: 20_000 }).toEqual(['DISRUPTION_CREATED', 'DISRUPTION_RESOLVED', 'DISRUPTION_UPDATED', 'SCHEDULE_CHANGED']);
  expect(await inbox(optedOut.headers)).toEqual([]);
  expect(await inbox(unrelated.headers)).toEqual([]);

  await page.getByTestId('nav-notifications-link').click();
  await expect(page.getByRole('heading', { name: 'Inbox' })).toBeVisible();
  await expect(page.getByText(`Planned trip changed: Revised ${label}`, { exact: true })).toHaveCount(1);
  await expect(page.getByText('Disruption resolved on your subscribed route', { exact: true })).toHaveCount(1);
});
