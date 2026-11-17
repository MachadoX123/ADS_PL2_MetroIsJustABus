import { test, expect } from '@playwright/test';

test.describe('account-creation (TASK-ACC-10): End-to-End Acceptance Tests', () => {
  const uniqueTimestamp = Date.now();
  const testPassenger = {
    name: 'Carlos Mendes',
    email: `carlos.mendes.${uniqueTimestamp}@example.com`,
    password: 'Password123',
  };

  test('rootRoute_unauthenticatedVisitor_redirectsToLines', async ({ page }) => {
    // Root route redirects to /lines per AS-19
    await page.goto('/');
    await expect(page).toHaveURL(/\/lines/);
    await expect(
      page.getByRole('heading', { name: /Public Timetables & Lines/i })
    ).toBeVisible();
  });

  test('viewLines_unauthenticatedVisitor_allowsPublicAccessWithoutLogin', async ({ page }) => {
    // E2E-01: Visitor loads /lines and views timetables without logging in (REQ-ACC-08, Scenario 5)
    await page.goto('/lines');

    // Asserts page renders public timetable view without redirection to /login or /register
    await expect(page).toHaveURL(/\/lines/);
    await expect(
      page.getByRole('heading', { name: /Public Timetables & Lines/i })
    ).toBeVisible();
    await expect(
      page.getByText(/Public transit schedule viewable without authentication/i)
    ).toBeVisible();
  });

  test('register_validPassengerCredentials_redirectsToDashboardWithAuthenticatedSession', async ({
    page,
  }) => {
    // E2E-02: Visitor navigates to /register, registers with unique credentials, is redirected, and reaches dashboard (REQ-ACC-01, Scenario 1)
    await page.goto('/register');

    await expect(
      page.getByRole('heading', { name: /MetroIsJustABus/i })
    ).toBeVisible();

    // Fill registration form
    await page.getByLabel(/Full Name/i).fill(testPassenger.name);
    await page.getByLabel(/Email address/i).fill(testPassenger.email);
    await page.getByLabel(/^Password/i).fill(testPassenger.password);

    // Submit form
    const submitButton = page.getByTestId('register-submit-button');
    await submitButton.click();

    // Wait for redirection to dashboard
    await page.waitForURL('**/dashboard', { timeout: 10000 });
    await expect(page).toHaveURL(/\/dashboard/);

    // Assert authenticated UI state
    await expect(
      page.getByRole('heading', { name: /Passenger Dashboard/i })
    ).toBeVisible();
    await expect(page.getByText(/Welcome to MetroIsJustABus/i)).toBeVisible();

    // Verify session token persisted in localStorage
    const authStorage = await page.evaluate(() => {
      return localStorage.getItem('auth-storage');
    });
    expect(authStorage).not.toBeNull();
    const parsed = JSON.parse(authStorage || '{}');
    expect(parsed.state.isAuthenticated).toBe(true);
    expect(parsed.state.user.email).toBe(testPassenger.email.toLowerCase());
    expect(parsed.state.token).toBeTruthy();
  });

  test('register_duplicateEmailSubmission_displaysConflictAlertBanner', async ({
    page,
  }) => {
    // E2E-03: Visitor attempts to register with the same email again, asserting that the conflict alert appears (REQ-ACC-02, Scenario 2)
    await page.goto('/register');
    await page.evaluate(() => localStorage.clear());
    await page.reload();

    // Attempt to register with the exact same email (using uppercase to also verify case-insensitivity)
    await page.getByLabel(/Full Name/i).fill('Another Carlos');
    await page.getByLabel(/Email address/i).fill(testPassenger.email.toUpperCase());
    await page.getByLabel(/^Password/i).fill('DifferentPassword456');

    // Submit form
    const submitButton = page.getByTestId('register-submit-button');
    await submitButton.click();

    // Verify conflict alert banner appears
    const errorAlert = page.getByTestId('api-error-alert');
    await expect(errorAlert).toBeVisible({ timeout: 10000 });
    await expect(errorAlert).toContainText(
      'Unable to register with this email. If you already have an account, please try signing in.'
    );

    // Verify user remains on the registration page and was NOT redirected
    await expect(page).toHaveURL(/\/register/);
  });
});
