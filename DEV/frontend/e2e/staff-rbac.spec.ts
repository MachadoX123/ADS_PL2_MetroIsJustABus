import { randomUUID } from 'node:crypto';
import { test, expect } from '@playwright/test';

/**
 * End-to-End Acceptance Tests for Staff RBAC & Protected Staff Section (RF-017).
 * Verifies:
 * - Unauthenticated visitors accessing /staff see a generic 404 Not Found page.
 * - Authenticated passengers accessing /staff see a generic 404 Not Found page and receive 403 on /api/v1/staff/overview.
 * - Seeded staff user (staff@metroisjustabus.pt) logs in, lands on /staff, and sees the operational workspace.
 */
test.describe('staff-rbac (RF-017, TASK-RBAC-05)', () => {
  test('visitStaffRoute_unauthenticatedVisitor_displaysNotFoundWithoutRedirect', async ({ page, request }) => {
    await page.goto('/staff');

    await expect(page).toHaveURL(/\/staff$/);
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    await expect(page.getByText('Page Not Found')).toBeVisible();

    await page.goto('/staff/disruptions');
    await expect(page).toHaveURL(/\/staff\/disruptions$/);
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    await page.goto('/staff/network');
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    await page.goto('/staff/schedules');
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    await page.goto('/staff/ticket-catalogue');
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    await page.goto('/staff/reports');
    await expect(page.getByTestId('not-found-page')).toBeVisible();
    expect((await request.get('/api/v1/staff/lines')).status()).toBe(401);
    expect((await request.get('/api/v1/ticketing/staff/ticket-types')).status()).toBe(401);
    expect((await request.get('/api/v1/ticketing/staff/validation-activity')).status()).toBe(401);
  });

  test('visitStaffRoute_authenticatedPassenger_displaysNotFoundAndApiReturns403', async ({ page, request }) => {
    const email = `rbac.passenger.${randomUUID()}@example.com`;
    const password = 'Password123!';

    await page.goto('/register');
    await page.getByLabel(/Full name/i).fill('Passenger RBAC');
    await page.getByLabel(/Email address/i).fill(email);
    await page.getByLabel(/^Password/i).fill(password);
    const [registeredSession] = await Promise.all([
      page.waitForResponse((response) => new URL(response.url()).pathname === '/api/v1/auth/me'),
      page.getByTestId('register-submit-button').click(),
    ]);
    expect(registeredSession.status()).toBe(200);
    await registeredSession.finished();
    await expect(page).toHaveURL(/\/lines$/, { timeout: 10000 });

    // Navbar must NOT expose Staff Area to passenger
    await expect(page.getByTestId('nav-staff-link')).not.toBeVisible();

    for (const route of ['/staff', '/staff/disruptions', '/staff/network', '/staff/schedules',
      '/staff/ticket-catalogue', '/staff/reports']) {
      const [session] = await Promise.all([
        page.waitForResponse((response) => new URL(response.url()).pathname === '/api/v1/auth/me'),
        page.goto(route),
      ]);
      expect(session.status()).toBe(200);
      await session.finished();
      await expect(page.getByTestId('not-found-page')).toBeVisible();
    }

    // Backend API enforces 403 FORBIDDEN for passenger token
    const token = await page.evaluate(() => {
      const raw = localStorage.getItem('auth-storage');
      return raw ? JSON.parse(raw)?.state?.token : null;
    });
    expect(token).toBeTruthy();
    const headers = { Authorization: `Bearer ${token}` };
    for (const path of ['/api/v1/staff/overview', '/api/v1/staff/lines', '/api/v1/ticketing/staff/ticket-types',
      '/api/v1/ticketing/staff/validation-activity']) {
      expect((await request.get(path, { headers })).status()).toBe(403);
    }
  });

  test('login_seededStaffCredentials_navigatesToRoleAwareStaffDashboard', async ({ page }) => {
    await page.goto('/login');
    await page.getByLabel(/Email address/i).fill('staff@metroisjustabus.pt');
    await page.getByLabel(/^Password/i).fill('staff@metroisjustabus.pt');
    await page.getByTestId('login-submit-button').click();

    await expect(page).toHaveURL(/\/dashboard$/, { timeout: 10000 });
    await expect(page.getByTestId('staff-dashboard')).toBeVisible();
    await expect(page.getByTestId('nav-dashboard-link')).toBeVisible();
    await expect(page.getByTestId('nav-staff-link')).not.toBeVisible();
    await expect(page.getByTestId('staff-disruptions-link')).not.toBeVisible();
    await expect(page.getByTestId('user-role-badge')).toHaveText('staff');

    const disruptionsCard = page.getByTestId('staff-section-disruptions');
    await expect(disruptionsCard).toBeVisible();
    await disruptionsCard.click();
    await expect(page).toHaveURL(/\/staff\/disruptions$/);
  });
});
