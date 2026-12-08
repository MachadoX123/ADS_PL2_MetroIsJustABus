import { randomUUID } from 'node:crypto';
import { expect, test } from '@playwright/test';

const TICKETING = '/api/v1/ticketing';
const STAFF_LINES = '/api/v1/staff/lines';
const LISBON = 'Europe/Lisbon';
const serviceTime = new Intl.DateTimeFormat('en-GB', {
  timeZone: LISBON, hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
});

test('validationActivity_acceptedValidationAfterTripRetirement_appearsInStaffReport', async ({ page, request }) => {
  const suffix = randomUUID().slice(0, 8);
  const lineName = `RF052 test line ${suffix}`;
  const tripNumber = `RF052-${suffix}`;

  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill('staff@metroisjustabus.pt');
  await page.getByLabel(/^Password/i).fill('staff@metroisjustabus.pt');
  const [staffLogin] = await Promise.all([
    page.waitForResponse((response) =>
      new URL(response.url()).pathname === '/api/v1/auth/login' && response.request().method() === 'POST'),
    page.getByTestId('login-submit-button').click(),
  ]);
  expect(staffLogin.status()).toBe(200);
  const { token: staffToken } = await staffLogin.json() as { token: string };
  const staff = { Authorization: `Bearer ${staffToken}` };
  await expect(page.getByTestId('staff-dashboard')).toBeVisible();

  const stopsResponse = await request.get('/api/v1/stops');
  expect(stopsResponse.status()).toBe(200);
  const activeStops = await stopsResponse.json() as { id: string }[];
  expect(activeStops.length).toBeGreaterThanOrEqual(2);
  const stops = activeStops.slice(0, 2);
  const newLine = await request.post(STAFF_LINES, {
    headers: staff, data: { name: lineName, stopIds: stops.map((stop) => stop.id) },
  });
  expect(newLine.status()).toBe(201);
  const { id: lineId } = await newLine.json() as { id: string };

  try {
    const now = new Date();
    const dayOfWeek = new Intl.DateTimeFormat('en-GB', { weekday: 'long', timeZone: LISBON }).format(now).toUpperCase();
    const serviceDate = new Intl.DateTimeFormat('sv-SE', {
      timeZone: LISBON, year: 'numeric', month: '2-digit', day: '2-digit',
    }).format(now);
    const schedules = `${STAFF_LINES}/${lineId}/schedules`;
    const newSchedule = await request.post(schedules, {
      headers: staff, data: { name: 'Report test schedule', dayOfWeek, operationalCondition: 'NORMAL' },
    });
    expect(newSchedule.status()).toBe(201);
    const { id: scheduleId } = await newSchedule.json() as { id: string };
    const trips = `${schedules}/${scheduleId}/planned-trips`;
    const newTrip = await request.post(trips, {
      headers: staff,
      data: {
        tripNumber, direction: 'OUTBOUND', capacity: 20,
        stopTimes: [
          { stopId: stops[0].id, expectedTime: serviceTime.format(now) },
          { stopId: stops[1].id, expectedTime: serviceTime.format(new Date(now.getTime() + 5 * 60_000)) },
        ],
      },
    });
    expect(newTrip.status()).toBe(201);
    const { id: plannedTripId } = await newTrip.json() as { id: string };

    const passenger = { email: `rf052.${randomUUID()}@example.test`, password: 'RF052-TestPassword123!' };
    const registration = await request.post('/api/v1/auth/register', {
      data: { ...passenger, name: 'RF052 Passenger' },
    });
    expect(registration.status()).toBe(201);
    const login = await request.post('/api/v1/auth/login', { data: passenger });
    expect(login.status()).toBe(200);
    const { token: passengerToken } = await login.json() as { token: string };
    const availableCatalogue = await request.get(`${TICKETING}/ticket-types`);
    expect(availableCatalogue.status()).toBe(200);
    const types = await availableCatalogue.json() as { id: string; code: string; name: string }[];
    const fare = types.find((type) => type.code === 'SINGLE_JOURNEY')!;
    expect(fare).toBeTruthy();
    const purchase = await request.post(`${TICKETING}/purchases`, {
      headers: { Authorization: `Bearer ${passengerToken}`, 'Idempotency-Key': randomUUID() },
      data: { ticketTypeId: fare.id },
    });
    expect(purchase.status()).toBe(201);
    const { ticketId } = await purchase.json() as { ticketId: string };
    const validation = await request.post(`${TICKETING}/validations`, {
      headers: { ...staff, 'Idempotency-Key': randomUUID() },
      data: { ticketId, plannedTripId, serviceDate },
    });
    expect(validation.status(), await validation.text()).toBe(201);
    const { validationId, outcome } = await validation.json() as { validationId: string; outcome: string };
    expect(outcome).toBe('ACCEPTED');
    const retired = await request.patch(`${trips}/${plannedTripId}`, {
      headers: staff, data: { isActive: false },
    });
    expect(retired.status()).toBe(200);

    await page.getByTestId('staff-section-validation-activity').click();
    await expect(page).toHaveURL(/\/staff\/reports$/);
    await page.getByLabel('Line', { exact: true }).selectOption(lineId);
    const historicalTrip = page.getByRole('option', { name: new RegExp(`${tripNumber}.*inactive`) });
    await expect(historicalTrip).toBeAttached();
    await page.getByLabel('Planned trip').selectOption(plannedTripId);
    await page.getByLabel('Ticket type').selectOption(fare.id);
    const [report] = await Promise.all([
      page.waitForResponse((response) => {
        const url = new URL(response.url());
        return url.pathname === `${TICKETING}/staff/validation-activity`
          && url.searchParams.get('plannedTripId') === plannedTripId;
      }),
      page.getByRole('button', { name: 'Apply filters' }).click(),
    ]);
    expect(report.status()).toBe(200);
    expect(await report.json()).toMatchObject({
      totalValidations: 1, distinctTickets: 1,
      items: [{ validationId, plannedTripId, serviceDate, ticketTypeId: fare.id }],
    });
    const row = page.getByRole('row').filter({ hasText: tripNumber });
    await expect(row.getByRole('cell', { name: fare.name, exact: true })).toBeVisible();
    const totals = page.getByRole('region', { name: 'Validation results' });
    await expect(totals.getByText('1', { exact: true })).toHaveCount(2);
  } finally {
    await request.patch(`${STAFF_LINES}/${lineId}`, { headers: staff, data: { isActive: false } });
  }
});
