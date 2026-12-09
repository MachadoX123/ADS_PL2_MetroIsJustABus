import { randomUUID } from 'node:crypto';
import { test, expect, type Page } from '@playwright/test';

/**
 * End-to-end tests for Disruption Management feature (TASK-DIS-15).
 *
 * Traceability:
 * - RF-007: Staff registers disruptions (DELAY/CANCELLATION/DIVERSION/OTHER)
 * - RF-008: Disruption scope (LINE, STOPS, TRIPS, PERIOD)
 * - RF-009: Staff updates and resolves disruptions
 * - RF-011: Active disruptions reflected in passenger info
 * - RF-013: Current state of affected daily occurrences
 * - RF-051: Staff management entry point
 */

const STAFF_EMAIL = 'staff@metroisjustabus.pt';
const STAFF_PASSWORD = 'staff@metroisjustabus.pt';

// Unique message per run so tests are idempotent
const runId = Date.now();

async function verifySessionAfter(page: Page, action: () => Promise<unknown>) {
  const [session] = await Promise.all([
    page.waitForResponse((response) => new URL(response.url()).pathname === '/api/v1/auth/me'),
    action(),
  ]);
  expect(session.status()).toBe(200);
  await session.finished();
}

async function loginAsStaff(page: Page) {
  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill(STAFF_EMAIL);
  await page.getByLabel(/^Password/i).fill(STAFF_PASSWORD);
  await verifySessionAfter(page, () => page.getByTestId('login-submit-button').click());
  await expect(page).toHaveURL(/\/dashboard$/);
}

async function createLineDisruption(
  page: Page,
  message: string,
  type: 'DELAY' | 'CANCELLATION' | 'DIVERSION' | 'OTHER' = 'DELAY',
) {
  await page.goto('/staff/disruptions/new');
  await page.getByTestId('type-select').selectOption(type);
  await page.getByTestId('message-input').fill(message);
  await page.getByTestId('scope-select').selectOption('LINE');
  await page.getByTestId('line-select').selectOption({ index: 1 });
  await page.getByTestId('submit-button').click();
  await page.waitForURL('**/staff/disruptions', { timeout: 10000 });
}

test.describe('disruption-management: Staff Access Control (RF-051)', () => {

  test('staffDisruptions_unauthenticated_showsNotFound', async ({ page }) => {
    for (const route of ['/staff/disruptions', '/staff/disruptions/new',
      '/staff/disruptions/00000000-0000-4000-8000-000000000001/edit']) {
      await page.goto(route);
      await expect(page.getByTestId('not-found-page')).toBeVisible();
    }
  });

  test('staffDisruptions_passengerUser_showsNotFound', async ({ page, request }) => {
    // Register a passenger user
    const passengerEmail = `passenger.${runId}@example.com`;
    const registration = await request.post('/api/v1/auth/register', {
      data: { email: passengerEmail, password: 'Passenger123!', name: 'Test Passenger' },
    });
    expect(registration.status()).toBe(201);

    // Login as passenger
    await page.goto('/login');
    await page.getByLabel(/Email address/i).fill(passengerEmail);
    await page.getByLabel(/^Password/i).fill('Passenger123!');
    await verifySessionAfter(page, () => page.getByTestId('login-submit-button').click());
    await expect(page).toHaveURL(/\/dashboard$/);

    for (const route of ['/staff/disruptions', '/staff/disruptions/new',
      '/staff/disruptions/00000000-0000-4000-8000-000000000001/edit']) {
      await verifySessionAfter(page, () => page.goto(route));
      await expect(page.getByTestId('not-found-page')).toBeVisible();
    }
  });

  test('staffDisruptions_staffUser_seesManagementPage', async ({ page }) => {
    await loginAsStaff(page);
    await page.goto('/staff/disruptions');
    await expect(page).toHaveURL(/\/staff\/disruptions/);
    await expect(page.getByTestId('new-disruption-button')).toBeVisible();
  });
});

test.describe('disruption-management: Staff CRUD via UI (RF-007, RF-009)', () => {

  test('createLineDelay_staffSeesItInList', async ({ page }) => {
    // RF-007: Staff registers a line-wide delay
    await loginAsStaff(page);
    const message = `E2E line delay test ${runId}`;
    await createLineDisruption(page, message, 'DELAY');

    // Should appear in the list
    await expect(page.getByText(message)).toBeVisible();
  });

  test('createStopCancellation_staffSeesItInList', async ({ page }) => {
    // RF-007 + RF-008: Stop-specific cancellation
    await loginAsStaff(page);
    const message = `E2E stop cancellation ${runId}`;

    await page.goto('/staff/disruptions/new');
    await page.getByTestId('type-select').selectOption('CANCELLATION');
    await page.getByTestId('message-input').fill(message);
    await page.getByTestId('scope-select').selectOption('STOPS');

    // Select first stop checkbox
    const stopsPicker = page.getByTestId('stops-picker');
    await expect(stopsPicker).toBeVisible();
    await stopsPicker.locator('input[type="checkbox"]').first().check();

    await page.getByTestId('submit-button').click();
    await page.waitForURL('**/staff/disruptions', { timeout: 10000 });
    await expect(page.getByText(message)).toBeVisible();

    // Clean up so stops[0] is not left CANCELLED for subsequent tests
    await page.getByText(message).click();
    await page.waitForURL(/\/staff\/disruptions\/[a-f0-9-]+$/, { timeout: 10000 });
    await page.getByTestId('detail-resolve-button').click();
    await expect(page.getByTestId('detail-status')).toHaveText(/RESOLVED/i);
  });

  test('viewDetail_staffSeesTypeMessageAndStatus', async ({ page }) => {
    // RF-051: Staff retrieves a single disruption
    await loginAsStaff(page);
    const message = `E2E detail test ${runId}`;
    await createLineDisruption(page, message, 'DIVERSION');

    // Click on the disruption row to view detail
    await page.getByText(message).click();
    await page.waitForURL(/\/staff\/disruptions\/[a-f0-9-]+$/, { timeout: 10000 });

    await expect(page.getByTestId('disruption-detail')).toBeVisible();
    await expect(page.getByTestId('detail-type')).toHaveText(/DIVERSION/i);
    await expect(page.getByTestId('detail-status')).toHaveText(/ACTIVE/i);
    await expect(page.getByTestId('disruption-detail').getByText(message)).toBeVisible();
  });

  test('manageDisruption_staffStartsFromDashboard_editsAndResolves', async ({ page }) => {
    await loginAsStaff(page);
    const message = `RF051 delay ${randomUUID()}`;
    const revision = `Revised ${message}`;
    await page.getByTestId('staff-section-disruptions').click();
    await page.getByTestId('new-disruption-button').click();
    await page.getByTestId('type-select').selectOption('DELAY');
    await page.getByTestId('message-input').fill(message);
    await page.getByTestId('line-select').selectOption({ index: 1 });
    await page.getByTestId('submit-button').click();

    await expect(page).toHaveURL(/\/staff\/disruptions$/);
    await page.getByRole('link', { name: message, exact: true }).click();
    await expect(page.getByTestId('detail-status')).toHaveText('ACTIVE');
    const detailsUrl = page.url();
    await page.getByRole('link', { name: 'Edit Disruption' }).click();
    await expect(page.getByTestId('message-input')).toHaveValue(message);
    await page.getByTestId('message-input').fill(revision);
    await page.getByRole('button', { name: 'Save changes' }).click();
    await expect(page).toHaveURL(detailsUrl);
    await verifySessionAfter(page, () => page.reload());
    await expect(page.getByTestId('disruption-detail').getByText(revision, { exact: true })).toBeVisible();
    await expect(page.getByTestId('detail-status')).toHaveText('ACTIVE');

    const staleDraft = await page.context().newPage();
    try {
      await verifySessionAfter(staleDraft, () => staleDraft.goto(`${detailsUrl}/edit`));
      await expect(staleDraft.getByTestId('message-input')).toHaveValue(revision);
      await page.getByTestId('detail-resolve-button').click();
      await expect(page.getByTestId('detail-status')).toHaveText('RESOLVED');

      await staleDraft.getByTestId('message-input').fill('Late edit');
      const [rejectedEdit] = await Promise.all([
        staleDraft.waitForResponse((response) => response.request().method() === 'PATCH'
          && new URL(response.url()).pathname.startsWith('/api/v1/disruptions/')),
        staleDraft.getByRole('button', { name: 'Save changes' }).click(),
      ]);
      expect(rejectedEdit.status()).toBe(409);
      await expect(staleDraft).toHaveURL(detailsUrl);
      await expect(staleDraft.getByTestId('detail-status')).toHaveText('RESOLVED');
      await expect(staleDraft.getByTestId('disruption-detail').getByText(revision, { exact: true })).toBeVisible();
    } finally {
      await staleDraft.close();
    }

    await expect(page.getByRole('link', { name: 'Edit Disruption' })).toHaveCount(0);
    await verifySessionAfter(page, () => page.goto(`${detailsUrl}/edit`));
    await expect(page).toHaveURL(detailsUrl);
    await expect(page.getByTestId('detail-status')).toHaveText('RESOLVED');
    await page.getByRole('button', { name: 'Back to list' }).click();
    await page.getByRole('button', { name: 'Resolved', exact: true }).click();
    await expect(page.getByTestId('disruption-row').filter({ hasText: revision })).toBeVisible();
  });

  test('resolveAlreadyResolved_isIdempotent', async ({ page, request }) => {
    // RF-009: Resolving an already-resolved disruption is idempotent
    await loginAsStaff(page);
    const message = `E2E idempotent resolve ${runId}`;
    await createLineDisruption(page, message, 'DELAY');

    // Get the disruption ID from the list page URL after clicking
    await page.getByText(message).click();
    await page.waitForURL(/\/staff\/disruptions\/([a-f0-9-]+)$/, { timeout: 10000 });
    const disruptionId = page.url().split('/').pop()!;

    // Resolve via API twice
    const token = await page.evaluate(() => {
      const stored = localStorage.getItem('auth-storage');
      return stored ? JSON.parse(stored).state?.token : null;
    });

    const firstResolve = await request.post(`/api/v1/disruptions/${disruptionId}/resolve`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(firstResolve.status()).toBe(200);

    const secondResolve = await request.post(`/api/v1/disruptions/${disruptionId}/resolve`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    expect(secondResolve.status()).toBe(200);
    const body = await secondResolve.json();
    expect(body.status).toBe('RESOLVED');
  });
});

test.describe('disruption-management: API Security (RF-007, RF-009)', () => {

  test('writeDisruption_guestOrPassenger_returns401Or403AndPreservesDisruption', async ({ request }) => {
    const path = '/api/v1/disruptions';
    const passenger = { email: `rf051.${randomUUID()}@example.com`, password: 'Passenger123!' };
    const registration = await request.post('/api/v1/auth/register', {
      data: { ...passenger, name: 'Test Passenger' },
    });
    expect(registration.status()).toBe(201);
    const passengerLogin = await request.post('/api/v1/auth/login', { data: passenger });
    expect(passengerLogin.status()).toBe(200);
    const passengerToken = (await passengerLogin.json() as { token: string }).token;
    const staffLogin = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    expect(staffLogin.status()).toBe(200);
    const staffToken = (await staffLogin.json() as { token: string }).token;
    const staff = { Authorization: `Bearer ${staffToken}` };
    const lines = await request.get('/api/v1/lines');
    expect(lines.status()).toBe(200);
    const [{ id: lineId }] = await lines.json() as { id: string }[];
    const data = { type: 'DELAY', message: `RF051 RBAC ${randomUUID()}`, scopeType: 'LINE', lineId };
    const created = await request.post(path, { headers: staff, data });
    expect(created.status()).toBe(201);
    const { id } = await created.json() as { id: string };
    const detail = `${path}/${id}`;

    try {
      for (const [headers, expected] of [
        [{}, 401],
        [{ Authorization: `Bearer ${passengerToken}` }, 403],
      ] as const) {
        expect((await request.post(path, { headers, data })).status()).toBe(expected);
        expect((await request.patch(detail, { headers, data: { message: 'Forbidden edit' } })).status()).toBe(expected);
        expect((await request.post(`${detail}/resolve`, { headers })).status()).toBe(expected);
      }
      const publicRead = await request.get(detail);
      expect(publicRead.status()).toBe(200);
      expect(await publicRead.json()).toMatchObject({ message: data.message, status: 'ACTIVE' });
    } finally {
      expect((await request.post(`${detail}/resolve`, { headers: staff })).status()).toBe(200);
    }
  });

  test('getDisruptions_unauthenticated_returns200', async ({ request }) => {
    // RF-011: Passenger can query active disruptions (read-only, public)
    const response = await request.get('/api/v1/disruptions?status=ACTIVE');
    expect(response.status()).toBe(200);
    const body = await response.json();
    expect(Array.isArray(body)).toBe(true);
  });

  test('createStopsDisruption_andQueryByStopId_jsonbQueriesWorkOnPostgres', async ({ request }) => {
    // Validates native JSONB queries (@>, to_jsonb, jsonb_array_elements_text) on real PostgreSQL
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    // Get a real stop ID
    const stopsResp = await request.get('/api/v1/stops');
    const stops = await stopsResp.json();
    const targetStop = stops[0];
    expect(targetStop).toBeDefined();

    // Create a STOPS-scope disruption
    const createResp = await request.post('/api/v1/disruptions', {
      headers: { Authorization: `Bearer ${token}` },
      data: {
        type: 'DIVERSION',
        message: `E2E JSONB stops test ${runId}`,
        scopeType: 'STOPS',
        stopIds: [targetStop.id],
      },
    });
    expect(createResp.status()).toBe(201);
    const created = await createResp.json();
    expect(created.scopeType).toBe('STOPS');
    expect(created.stopNames).toContain(targetStop.name);

    // Query the stop — its operationalState should reflect the STOPS disruption (RF-011)
    const stopResp = await request.get(`/api/v1/stops/${targetStop.id}`);
    expect(stopResp.status()).toBe(200);
    const stopBody = await stopResp.json();
    expect(stopBody.operationalState).toBe('DIVERTED');

    // List ACTIVE disruptions — the STOPS one should appear with stopNames resolved
    const listResp = await request.get('/api/v1/disruptions?status=ACTIVE');
    const activeList = await listResp.json();
    const found = activeList.find((d: { id: string }) => d.id === created.id);
    expect(found).toBeDefined();
    expect(found.stopNames).toContain(targetStop.name);

    // Clean up: resolve it
    await request.post(`/api/v1/disruptions/${created.id}/resolve`, {
      headers: { Authorization: `Bearer ${token}` },
    });
  });

  test('createDisruption_invalidType_returns400', async ({ request }) => {
    // Invalid disruption type rejected
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    const response = await request.post('/api/v1/disruptions', {
      headers: { Authorization: `Bearer ${token}` },
      data: {
        type: 'INVALID_TYPE',
        message: 'Bad type',
        scopeType: 'LINE',
        lineId: '00000000-0000-0000-0000-000000000001',
      },
    });
    expect(response.status()).toBe(400);
  });

  test('updateNonExistentDisruption_returns404', async ({ request }) => {
    // Update non-existent disruption returns 404
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    const response = await request.patch(
      '/api/v1/disruptions/00000000-0000-0000-0000-000000000000',
      {
        headers: { Authorization: `Bearer ${token}` },
        data: { message: 'Updated' },
      }
    );
    expect(response.status()).toBe(404);
  });
});

test.describe('disruption-management: Passenger Visibility (RF-011, RF-013)', () => {

  test('passengerSeesActiveDisruptionsBanner_onLinesPage', async ({ page, request }) => {
    // RF-011: Active disruptions reflected in passenger info
    // Create a disruption as staff first
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    // Get a line ID
    const linesResp = await request.get('/api/v1/lines');
    const lines = await linesResp.json();
    const lineId = lines[0]?.id;

    const uniqueMessage = `E2E banner test ${runId}`;
    await request.post('/api/v1/disruptions', {
      headers: { Authorization: `Bearer ${token}` },
      data: {
        type: 'DELAY',
        message: uniqueMessage,
        scopeType: 'LINE',
        lineId,
      },
    });

    // Now visit lines page as unauthenticated passenger
    await page.goto('/lines');
    await page.evaluate(() => localStorage.clear());

    // Banner should be visible with the disruption message
    const banner = page.getByTestId('active-disruptions-banner');
    await expect(banner).toBeVisible({ timeout: 10000 });
    await expect(banner).toContainText(uniqueMessage);
  });

  test('passengerSeesOperationalStateBadge_onLinesPage', async ({ page, request }) => {
    // RF-011: Line with active delay disruption shows DELAYED state
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    const linesResp = await request.get('/api/v1/lines');
    const lines = await linesResp.json();
    const targetLine = lines[0];

    await request.post('/api/v1/disruptions', {
      headers: { Authorization: `Bearer ${token}` },
      data: {
        type: 'CANCELLATION',
        message: `E2E badge test ${runId}`,
        scopeType: 'LINE',
        lineId: targetLine.id,
      },
    });

    await page.goto('/lines');
    await page.evaluate(() => localStorage.clear());

    // The line card for the disrupted line should show a CANCELLED badge
    const badge = page.getByTestId('operational-state-badge').filter({ hasText: /cancelled/i });
    await expect(badge.first()).toBeVisible({ timeout: 10000 });
  });

  test('noActiveDisruptions_noBannerShown', async ({ page, request }) => {
    // Resource with no active disruptions shows NORMAL — no banner
    // First resolve all active disruptions via API
    const loginResp = await request.post('/api/v1/auth/login', {
      data: { email: STAFF_EMAIL, password: STAFF_PASSWORD },
    });
    const { token } = await loginResp.json();

    const activeResp = await request.get('/api/v1/disruptions?status=ACTIVE', {
      headers: { Authorization: `Bearer ${token}` },
    });
    const activeDisruptions = await activeResp.json();
    for (const d of activeDisruptions) {
      await request.post(`/api/v1/disruptions/${d.id}/resolve`, {
        headers: { Authorization: `Bearer ${token}` },
      });
    }

    await page.goto('/lines');
    await page.evaluate(() => localStorage.clear());
    await page.waitForLoadState('networkidle');

    // No banner should be present
    await expect(page.getByTestId('active-disruptions-banner')).not.toBeVisible();
  });
});
