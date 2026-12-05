import { randomUUID } from 'node:crypto';
import { writeFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';

const lineId = '660e8400-e29b-41d4-a716-446655440000';
const scheduleId = '770e8400-e29b-41d4-a716-446655440000';
const tripId = 'b80e8400-e29b-41d4-a716-446655440037';
const linePath = `/lines/${lineId}`;
const schedulePath = `${linePath}/schedules/${scheduleId}`;

async function signIn(page: Page, email: string, password: string) {
  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill(email);
  await page.getByLabel(/^Password/i).fill(password);
  const [session] = await Promise.all([
    page.waitForResponse((response) =>
      new URL(response.url()).pathname === '/api/v1/auth/me' && response.request().method() === 'GET'),
    page.getByTestId('login-submit-button').click(),
  ]);
  expect(session.status()).toBe(200);
  expect(await session.finished()).toBeNull();
  await expect(page.getByTestId('logout-button')).toBeVisible();
  await expect(page).toHaveURL(/\/dashboard$/);
}

function tripCard(page: Page) {
  return page.getByRole('article').filter({
    has: page.getByRole('heading', { name: 'Trip #RF037-OCCUPANCY (OUTBOUND)' }),
  });
}

test('consultOccupancy_eventAndCapacityEditOnRealStack_refreshesPublicAvailabilityAndStaffCount',
  async ({ page, browser, request }) => {
    test.skip(process.env.RF037_E2E !== '1', 'Run with the RF-037 disposable Compose fixture.');
    test.setTimeout(60_000);
    const {
      RF037_STAFF_EMAIL: email, RF037_STAFF_PASSWORD: password, RF037_EVENT_SIGNAL: signal,
      RF037_TODAY: today, RF037_YESTERDAY: yesterday, RF037_TOMORROW: tomorrow,
    } = process.env;
    if (!email || !password || !signal || !today || !yesterday || !tomorrow) {
      throw new Error('The RF-037 Compose fixture is required.');
    }

    await page.goto(schedulePath);
    const date = page.getByLabel('Service date');
    const publicCard = tripCard(page);
    await expect(date).toHaveValue(today);
    await expect(date).toHaveAttribute('min', today);
    await expect(publicCard.getByText('Capacity: 1 passenger')).toBeVisible();
    await expect(publicCard.getByText('Available seats: 1')).toBeVisible();
    await expect(publicCard.getByText(/Accepted validations/)).toHaveCount(0);

    await date.fill(tomorrow);
    await expect(publicCard.getByText('Occupancy unavailable for this date.')).toBeVisible();
    await expect(publicCard.getByText('Capacity: 1 passenger')).toBeVisible();
    await date.fill(today);
    await expect(publicCard.getByText('Available seats: 1')).toBeVisible();
    const refresh = page.getByRole('button', { name: 'Refresh occupancy', exact: true });
    await expect(refresh).toBeEnabled();

    // The fixture publishes one event through Ticketing as soon as the initial view is confirmed.
    await writeFile(signal, 'ready\n');
    const occupancyPath = `/api/v1/lines/${lineId}/trip-occupancy?serviceDate=${today}`;
    await expect.poll(async () => {
      const response = await request.get(occupancyPath);
      expect(response.ok()).toBe(true);
      const { trips } = await response.json();
      return trips.find((trip: { plannedTripId: string }) => trip.plannedTripId === tripId)?.availableSeats;
    }, { timeout: 20_000 }).toBe(0);
    await expect(publicCard.getByText('Available seats: 1')).toBeVisible();
    await refresh.click();
    await expect(publicCard.getByText('Full', { exact: true })).toBeVisible();
    await expect(publicCard.getByText('Available seats: 0')).toBeVisible();

    const staffContext = await browser.newContext();
    try {
      const staffPage = await staffContext.newPage();
      await signIn(staffPage, email, password);
      await expect(staffPage.getByTestId('user-role-badge')).toHaveText('staff');
      await staffPage.getByRole('link', { name: /Trip Capacity & Occupancy/ }).click();
      await expect(staffPage).toHaveURL(/\/lines$/);
      await staffPage.locator(`a[href="${linePath}"]`).click();
      await staffPage.locator(`a[href="${schedulePath}"]`).click();
      await expect(staffPage).toHaveURL(schedulePath);

      const staffCard = tripCard(staffPage);
      const staffDate = staffPage.getByLabel('Service date');
      await expect(staffCard.getByText('Accepted validations: 1')).toBeVisible();
      await staffDate.fill(yesterday);
      await expect(staffCard.getByText('Accepted validations: 2')).toBeVisible();
      await expect(staffCard.getByText('Full', { exact: true })).toBeVisible();
      await staffDate.fill(today);
      await expect(staffCard.getByText('Accepted validations: 1')).toBeVisible();

      await staffCard.getByRole('spinbutton', { name: 'Total capacity' }).fill('3');
      await staffCard.getByRole('button', { name: 'Save capacity' }).click();
      await expect(staffCard.getByRole('status')).toHaveText('Capacity saved.');
      await expect(staffCard.getByText('Capacity: 3 passengers')).toBeVisible();
      await expect(staffCard.getByText('Available seats: 2')).toBeVisible();
      await expect(staffCard.getByText('Full', { exact: true })).toHaveCount(0);
    } finally {
      await staffContext.close();
    }

    const passenger = { email: `passenger-${randomUUID()}@example.test`, password: 'Rf037Passenger123!' };
    const registered = await request.post('/api/v1/auth/register', {
      data: { ...passenger, name: 'RF-037 Test Passenger' },
    });
    expect(registered.status()).toBe(201);
    await signIn(page, passenger.email, passenger.password);
    await expect(page.getByTestId('staff-section-trip-capacity')).toHaveCount(0);
    await page.goto(schedulePath);
    await expect(page.getByTestId('user-greeting')).toContainText('RF-037 Test Passenger');
    await expect(publicCard.getByRole('button', { name: 'Save capacity' })).toHaveCount(0);
    await expect(publicCard.getByText('Available seats: 2')).toBeVisible();
    await expect(publicCard.getByText(/Accepted validations/)).toHaveCount(0);
  },
);
