import { test, expect } from '@playwright/test';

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

async function loginAsStaff(page: import('@playwright/test').Page) {
  await page.goto('/login');
  await page.evaluate(() => localStorage.clear());
  await page.reload();
  await page.getByLabel(/Email address/i).fill(STAFF_EMAIL);
  await page.getByLabel(/^Password/i).fill(STAFF_PASSWORD);
  await page.getByTestId('login-submit-button').click();
  await page.waitForURL('**/dashboard', { timeout: 10000 });
}

async function createLineDisruption(
  page: import('@playwright/test').Page,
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

  test('staffDisruptions_unauthenticated_redirectsToLogin', async ({ page }) => {
    await page.goto('/staff/disruptions');
    await page.evaluate(() => localStorage.clear());
    await page.reload();
    // RequireStaff renders generic 404 Not Found for unauthenticated visitors
    await expect(page.getByTestId('not-found-page')).toBeVisible();
  });

  test('staffDisruptions_passengerUser_redirectsAway', async ({ page, request }) => {
    // Register a passenger user
    const passengerEmail = `passenger.${runId}@example.com`;
    await request.post('/api/v1/auth/register', {
      data: { email: passengerEmail, password: 'Passenger123!', name: 'Test Passenger' },
    });

    // Login as passenger
    await page.goto('/login');
    await page.getByLabel(/Email address/i).fill(passengerEmail);
    await page.getByLabel(/^Password/i).fill('Passenger123!');
    await page.getByTestId('login-submit-button').click();
    await page.waitForURL('**/dashboard', { timeout: 10000 });

    // Try to access staff disruptions — RequireStaff renders generic 404 Not Found
    await page.goto('/staff/disruptions');
    await expect(page.getByTestId('not-found-page')).toBeVisible();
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

  test('resolveDisruption_staffResolvesAndStatusChanges', async ({ page }) => {
    // RF-009: Staff resolves an active disruption
    await loginAsStaff(page);
    const message = `E2E resolve test ${runId}`;
    await createLineDisruption(page, message, 'DELAY');

    // Click row → detail → resolve
    await page.getByText(message).click();
    await page.waitForURL(/\/staff\/disruptions\/[a-f0-9-]+$/, { timeout: 10000 });
    await page.getByTestId('detail-resolve-button').click();

    // After resolve, status should show RESOLVED
    await expect(page.getByTestId('detail-status')).toHaveText(/RESOLVED/i);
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

  test('createDisruption_unauthenticated_returns401', async ({ request }) => {
    // RF-007: Unauthenticated user cannot register a disruption
    const response = await request.post('/api/v1/disruptions', {
      data: {
        type: 'DELAY',
        message: 'Should fail',
        scopeType: 'LINE',
        lineId: '00000000-0000-0000-0000-000000000001',
      },
    });
    expect([401, 403]).toContain(response.status());
  });

  test('resolveDisruption_unauthenticated_returns401', async ({ request }) => {
    // RF-009: Unauthenticated user cannot resolve
    const response = await request.post(
      '/api/v1/disruptions/00000000-0000-0000-0000-000000000001/resolve'
    );
    expect([401, 403]).toContain(response.status());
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
