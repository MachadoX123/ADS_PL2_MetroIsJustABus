import { randomUUID } from 'node:crypto';
import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

/**
 * TASK-TKP-15: HTTP + browser tests against the ACTUAL running Compose services.
 * No purchase/database/payment behavior is mocked by this file.
 * Prerequisites: Core + Ticketing + Frontend + Nginx + PostgreSQL running,
 * simulator in APPROVE mode, and at least one staff-configured available fare.
 * This creates unique test passengers, purchases and issued tickets in the
 * local database. Run only against an isolated DEVELOPMENT environment.
 *
 * These tests are additional to the PostgreSQL/Testcontainers suite covering
 * rejected/unknown payments, Saga compensation, pass validity and all 4 fares.
 */

type TicketType = {
  id: string;
  code: string;
  name: string;
  price: string;
  currency: string;
  journeyLimit: number | null;
  validityPolicy: string | null;
};

type PurchaseResponse = {
  purchaseId: string;
  purchaseStatus: string;
  ticketId: string | null;
  ticketState: string | null;
  amount: string;
  currency: string;
};

type TicketSummary = {
  ticketId: string;
  ticketTypeId: string;
  ticketTypeName: string;
  state: string;
  remainingJourneys: number | null;
  firstValidatedAt: string | null;
  expiresAt: string | null;
};

type Passenger = { email: string; password: string; token: string };

const ROOT = '/api/v1/ticketing';
const PASSWORD = 'TKP15-Test-Password123!';

async function configuredFare(request: APIRequestContext): Promise<TicketType> {
  const response = await request.get(`${ROOT}/ticket-types`);
  expect(response.status(), 'Ticketing catalogue must be reachable through Nginx').toBe(200);
  const fares = (await response.json()) as TicketType[];
  const requestedCode = process.env.TKP_E2E_TICKET_TYPE_CODE;
  const selected = requestedCode ? fares.find((fare) => fare.code === requestedCode) : fares[0];
  if (!selected) {
    throw new Error(
      `TASK-TKP-15 requires an available ticket type in the local catalogue` +
      (requestedCode ? ` (code=${requestedCode})` : '') +
      '. The feature must not invent production fares; configure a test-only fare before running.'
    );
  }
  return selected;
}

async function registerPassenger(request: APIRequestContext): Promise<Passenger> {
  const email = `tkp15.${randomUUID()}@example.com`;
  const name = 'TKP15 Test Passenger';
  const register = await request.post('/api/v1/auth/register', {
    data: { name, email, password: PASSWORD },
  });
  expect(register.status(), `Core register failed: ${await register.text()}`).toBe(201);
  const login = await request.post('/api/v1/auth/login', {
    data: { email, password: PASSWORD },
  });
  expect(login.status(), `Core login failed: ${await login.text()}`).toBe(200);
  const token = (await login.json() as { token?: string }).token;
  expect(token, 'Core must return a JWT').toBeTruthy();
  return { email, password: PASSWORD, token: token! };
}

function bearer(passenger: Passenger) {
  return { Authorization: `Bearer ${passenger.token}` };
}

async function buyViaApi(
  request: APIRequestContext,
  passenger: Passenger,
  fare: TicketType,
  key: string
) {
  return request.post(`${ROOT}/purchases`, {
    headers: { ...bearer(passenger), 'Idempotency-Key': key },
    data: { ticketTypeId: fare.id },
  });
}

async function ticketsFor(request: APIRequestContext, passenger: Passenger): Promise<TicketSummary[]> {
  const response = await request.get(`${ROOT}/tickets`, { headers: bearer(passenger) });
  expect(response.status(), `My Tickets response: ${await response.text()}`).toBe(200);
  return (await response.json()) as TicketSummary[];
}

async function logInOnPage(page: Page, passenger: Passenger) {
  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill(passenger.email);
  await page.getByLabel(/^Password/i).fill(passenger.password);
  await page.getByTestId('login-submit-button').click();
  await expect(page).toHaveURL(/\/dashboard$/, { timeout: 10000 });
  await expect(page.getByTestId('logout-button')).toBeVisible();
}

// Existing Playwright project uses Chromium and http://localhost by default.
// Each test uses a fresh, randomly named user/key so reruns cannot collide.
test.describe('TASK-TKP-15 — Ticket Purchase full-stack acceptance', () => {
  test('purchase_AuthenticatedPassengerUi_IssuesOneTicketAndRetainsItAfterNewLogin (Scenarios 1, 11-partial)', async ({ page, request }) => {
    const fare = await configuredFare(request);
    const passenger = await registerPassenger(request);

    await logInOnPage(page, passenger);
    await page.goto('/tickets/catalogue');
    await expect(page.getByRole('heading', { name: 'Ticket Catalogue' })).toBeVisible();
    await page.getByRole('button', { name: `Buy ${fare.name}`, exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`/tickets/checkout/${fare.id}$`));
    await expect(page.getByRole('heading', { name: 'Confirm Purchase' })).toBeVisible();

    const [httpResponse] = await Promise.all([
      page.waitForResponse((response) => response.url().includes(`${ROOT}/purchases`)
        && response.request().method() === 'POST'),
      page.getByRole('button', { name: 'Confirm purchase' }).click(),
    ]);
    expect(httpResponse.status()).toBe(201);
    const result = (await httpResponse.json()) as PurchaseResponse;
    expect(result.purchaseStatus).toBe('COMPLETED');
    expect(result.ticketState).toBe('COMPRADO');
    expect(result.ticketId).toBeTruthy();
    expect(result.amount).toBe(fare.price);
    expect(result.currency).toBe(fare.currency);
    await expect(page.getByTestId('purchase-completed')).toBeVisible();

    await page.getByRole('link', { name: 'View My Tickets' }).click();
    await expect(page).toHaveURL(/\/tickets$/);
    const card = page.getByTestId('passenger-ticket').filter({ hasText: result.ticketId! });
    await expect(card).toBeVisible();
    await expect(card).toContainText(fare.name);
    await expect(card).toContainText('Purchased');
    await expect(card).toContainText('First validation: Not yet set');
    if (fare.journeyLimit === null) {
      await expect(card).toContainText('Expires: Not yet set');
    } else {
      await expect(card).toContainText('Expires:');
      await expect(card).not.toContainText('Expires: Not yet set');
    }
    await expect(page.getByTestId('passenger-ticket')).toHaveCount(1);

    const persisted = await ticketsFor(request, passenger);
    expect(persisted).toHaveLength(1);
    expect(persisted[0].ticketId).toBe(result.ticketId);
    expect(persisted[0].ticketTypeId).toBe(fare.id);
    expect(persisted[0].state).toBe('COMPRADO');
    expect(persisted[0].remainingJourneys).toBe(fare.journeyLimit);
    expect(persisted[0].firstValidatedAt).toBeNull();
    if (fare.journeyLimit === null) {
      expect(persisted[0].expiresAt).toBeNull();
    } else {
      expect(persisted[0].expiresAt).not.toBeNull();
      expect(Date.parse(persisted[0].expiresAt!)).toBeGreaterThan(Date.now());
    }

    const revokedToken = passenger.token;
    await page.getByTestId('logout-button').click();
    await expect(page).toHaveURL(/\/login$/);
    const revoked = await request.get(`${ROOT}/tickets`, {
      headers: { Authorization: `Bearer ${revokedToken}` },
    });
    // Core logout increments the token version: ALL earlier tokens for
    // this user, including a separate API login, must be invalidated.
    expect(revoked.status()).toBe(401);
    await logInOnPage(page, passenger);
    await page.goto('/tickets');
    await expect(page.getByTestId('passenger-ticket').filter({ hasText: result.ticketId! })).toBeVisible();
  });

  test('purchase_AnonymousRequest_IsDeniedByRealTicketingSecurity (Scenario 2)', async ({ request }) => {
    const fare = await configuredFare(request);
    const unauthenticated = await request.post(`${ROOT}/purchases`, {
      headers: { 'Idempotency-Key': `tkp15-${randomUUID()}` },
      data: { ticketTypeId: fare.id },
    });
    expect(unauthenticated.status()).toBe(401);
    const error = (await unauthenticated.json()) as { error?: { code: string } };
    expect(error.error?.code).toBeTruthy();
    const hiddenList = await request.get(`${ROOT}/tickets`);
    expect(hiddenList.status()).toBe(401);
  });

  test('purchase_SameKeyReplayAndConcurrentRequests_ProduceAtMostOneTicketPerOperation (Scenario 4)', async ({ request }) => {
    test.setTimeout(60000); // Real concurrency/DB checks are slower than pure UI tests.
    const fare = await configuredFare(request);
    const passenger = await registerPassenger(request);
    const key = `tkp15-${randomUUID()}`;
    const first = await buyViaApi(request, passenger, fare, key);
    expect(first.status(), await first.text()).toBe(201);
    const initial = (await first.json()) as PurchaseResponse;
    expect(initial.purchaseStatus).toBe('COMPLETED');
    const replay = await buyViaApi(request, passenger, fare, key);
    expect(replay.status(), await replay.text()).toBe(200);
    const repeated = (await replay.json()) as PurchaseResponse;
    expect(repeated.purchaseId).toBe(initial.purchaseId);
    expect(repeated.ticketId).toBe(initial.ticketId);

    const concurrentKey = `tkp15-concurrent-${randomUUID()}`;
    const responses = await Promise.all(Array.from({ length: 4 }, () =>
      buyViaApi(request, passenger, fare, concurrentKey)
    ));
    for (const response of responses) {
      expect([200, 201, 202], `Concurrent replay returned ${response.status()}: ${await response.text()}`)
        .toContain(response.status());
    }
    const concurrentPurchaseIds = (await Promise.all(responses.map(async (response) =>
      ((await response.json()) as PurchaseResponse).purchaseId
    )));
    expect(new Set(concurrentPurchaseIds).size).toBe(1);

    await expect.poll(async () => {
      const response = await buyViaApi(request, passenger, fare, concurrentKey);
      if (response.status() !== 200 && response.status() !== 201) return null;
      const body = (await response.json()) as PurchaseResponse;
      return body.purchaseStatus === 'COMPLETED' ? body.ticketId : null;
    }, { timeout: 15000, message: 'The unique concurrent operation should complete exactly once' }).not.toBeNull();

    const owned = await ticketsFor(request, passenger);
    expect(owned).toHaveLength(2); // One initial key + one concurrent key.
    expect(new Set(owned.map((ticket) => ticket.ticketId)).size).toBe(2);
    expect(owned.some((ticket) => ticket.ticketId === initial.ticketId)).toBe(true);
  });

  test('tickets_TwoRealPassengers_OnlySeeOwnPurchasedTickets (Scenario 6)', async ({ request }) => {
    const fare = await configuredFare(request);
    const a = await registerPassenger(request);
    const b = await registerPassenger(request);
    const resultA = await buyViaApi(request, a, fare, `tkp15-${randomUUID()}`);
    const resultB = await buyViaApi(request, b, fare, `tkp15-${randomUUID()}`);
    expect(resultA.status(), await resultA.text()).toBe(201);
    expect(resultB.status(), await resultB.text()).toBe(201);
    const purchaseA = (await resultA.json()) as PurchaseResponse;
    const purchaseB = (await resultB.json()) as PurchaseResponse;
    expect(purchaseA.ticketId).not.toBe(purchaseB.ticketId);

    const [ticketsA, ticketsB] = await Promise.all([ticketsFor(request, a), ticketsFor(request, b)]);
    expect(ticketsA.map((item) => item.ticketId)).toEqual([purchaseA.ticketId]);
    expect(ticketsB.map((item) => item.ticketId)).toEqual([purchaseB.ticketId]);

    // Adding an untrusted passengerId query must never override the JWT owner.
    const spoofed = await request.get(`${ROOT}/tickets?passengerId=${randomUUID()}`, {
      headers: bearer(a),
    });
    expect(spoofed.status()).toBe(200);
    expect(((await spoofed.json()) as TicketSummary[]).map((item) => item.ticketId))
      .toEqual([purchaseA.ticketId]);
  });

  test('purchase_NotificationsUnavailable_DoesNotBlockCompletedPurchase (Scenario 9; opt-in outage)', async ({ request }) => {
    test.skip(process.env.TKP_E2E_NOTIFICATIONS_DOWN !== '1',
      'Run only after intentionally stopping Notifications in the isolated local Compose stack.');
    // Prevent false positives: a green purchase with Notifications still up
    // is not evidence that a Notifications outage was tolerated.
    const unavailable = await request.get('/api/v1/notifications/health');
    expect([502, 503, 504], 'Notifications must genuinely be unreachable through Nginx')
      .toContain(unavailable.status());
    const fare = await configuredFare(request);
    const passenger = await registerPassenger(request);
    const purchased = await buyViaApi(request, passenger, fare, `tkp15-outage-${randomUUID()}`);
    expect(purchased.status(), await purchased.text()).toBe(201);
    const response = (await purchased.json()) as PurchaseResponse;
    expect(response.purchaseStatus).toBe('COMPLETED');
    expect(response.ticketId).toBeTruthy();
    const owned = await ticketsFor(request, passenger);
    expect(owned.map((item) => item.ticketId)).toContain(response.ticketId);
  });
});
