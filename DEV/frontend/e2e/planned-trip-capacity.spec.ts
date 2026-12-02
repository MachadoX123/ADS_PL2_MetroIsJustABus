import { randomUUID } from 'node:crypto';
import { expect, test, type Page } from '@playwright/test';

const lineId = '660e8400-e29b-41d4-a716-446655440000';
const scheduleId = '770e8400-e29b-41d4-a716-446655440000';
const tripNumber = 'RF033-CAPACITY';
const schedulePath = `/lines/${lineId}/schedules/${scheduleId}`;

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
  await page.goto(schedulePath);
}

function tripCard(page: Page) {
  return page.getByRole('article').filter({
    has: page.getByRole('heading', { name: `Trip #${tripNumber} (OUTBOUND)` }),
  });
}

test('editCapacity_staffAndPassengerOnRealStack_enforcesRoleAndPersistsAfterReload', async ({ page, browser, request }) => {
  test.skip(process.env.RF033_E2E !== '1', 'Run against a disposable Compose stack with the RF-033 fixtures.');
  const email = process.env.RF033_STAFF_EMAIL;
  const password = process.env.RF033_STAFF_PASSWORD;
  if (!email || !password) throw new Error('RF-033 staff credentials are required for the isolated test.');

  await signIn(page, email, password);
  await expect(page.getByTestId('user-role-badge')).toHaveText('staff');
  const card = tripCard(page);
  await expect(card.getByText('Capacity not configured')).toBeVisible();
  await card.getByRole('spinbutton', { name: 'Total capacity' }).fill('48');
  await card.getByRole('button', { name: 'Save capacity' }).click();
  await expect(card.getByRole('status')).toHaveText('Capacity saved.');
  await expect(card.getByText('Capacity: 48 passengers')).toBeVisible();

  await page.reload();
  await expect(card.getByText('Capacity: 48 passengers')).toBeVisible();
  await expect(card.getByRole('spinbutton', { name: 'Total capacity' })).toHaveValue('48');

  const passenger = { email: `passenger-${randomUUID()}@example.test`, password: 'Rf033Passenger123!' };
  const registered = await request.post('/api/v1/auth/register', {
    data: { ...passenger, name: 'RF-033 Test Passenger' },
  });
  expect(registered.status()).toBe(201);

  const guestContext = await browser.newContext();
  try {
    const passengerPage = await guestContext.newPage();
    await passengerPage.goto(schedulePath);
    await expect(tripCard(passengerPage).getByText('Capacity: 48 passengers')).toBeVisible();
    await expect(tripCard(passengerPage).getByRole('button', { name: 'Save capacity' })).toHaveCount(0);

    await signIn(passengerPage, passenger.email, passenger.password);
    await expect(tripCard(passengerPage).getByText('Capacity: 48 passengers')).toBeVisible();
    await expect(tripCard(passengerPage).getByRole('button', { name: 'Save capacity' })).toHaveCount(0);
  } finally {
    await guestContext.close();
  }
});
