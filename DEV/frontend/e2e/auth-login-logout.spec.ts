import { test, expect } from '@playwright/test';

test.describe('login-logout (TASK-AUTH-09): End-to-End Acceptance Tests', () => {
  const uniqueTimestamp = Date.now();
  const testUser = {
    name: 'Ana Silva',
    email: `ana.silva.${uniqueTimestamp}@example.com`,
    password: 'SecurePassword123!',
  };

  test.beforeAll(async ({ request }) => {
    // Seed test user via backend registration API
    await request.post('/api/v1/auth/register', {
      data: {
        email: testUser.email,
        password: testUser.password,
        name: testUser.name,
      },
    });
  });

  test('login_validCredentials_authenticatesUserAndShowsNavbarGreeting', async ({ page }) => {
    // 1. Navigate to login page
    await page.goto('/login');
    await page.evaluate(() => localStorage.clear());
    await page.reload();

    await expect(page.getByRole('heading', { name: /MetroIsJustABus/i })).toBeVisible();

    // 2. Fill login form
    await page.getByLabel(/Email address/i).fill(testUser.email);
    await page.getByLabel(/^Password/i).fill(testUser.password);

    // 3. Submit
    await page.getByTestId('login-submit-button').click();

    // 4. Verify redirected to dashboard
    await page.waitForURL('**/dashboard', { timeout: 10000 });
    await expect(page).toHaveURL(/\/dashboard/);
    await expect(page.getByRole('heading', { name: /Passenger Dashboard/i })).toBeVisible();

    // 5. Verify Navbar reflects authenticated state
    await expect(page.getByTestId('user-greeting')).toContainText(testUser.name);
    await expect(page.getByTestId('user-role-badge')).toHaveText('passenger');
    await expect(page.getByTestId('logout-button')).toBeVisible();

    // 6. Verify localStorage contains auth token
    const authStorage = await page.evaluate(() => localStorage.getItem('auth-storage'));
    expect(authStorage).not.toBeNull();
    const parsed = JSON.parse(authStorage || '{}');
    expect(parsed.state.isAuthenticated).toBe(true);
    expect(parsed.state.token).toBeTruthy();
  });

  test('login_incorrectPassword_displaysInvalidCredentialsAlert', async ({ page }) => {
    // 1. Navigate to login
    await page.goto('/login');
    await page.evaluate(() => localStorage.clear());
    await page.reload();

    // 2. Submit wrong password
    await page.getByLabel(/Email address/i).fill(testUser.email);
    await page.getByLabel(/^Password/i).fill('CompletelyWrongPassword999!');
    await page.getByTestId('login-submit-button').click();

    // 3. Verify 401 error alert banner
    const alert = page.getByTestId('api-error-alert');
    await expect(alert).toBeVisible();
    await expect(alert).toHaveText(/Invalid email or password/i);

    // 4. Verify still on /login and unauthenticated
    await expect(page).toHaveURL(/\/login/);
    const authStorage = await page.evaluate(() => localStorage.getItem('auth-storage'));
    const parsed = JSON.parse(authStorage || '{}');
    expect(parsed.state?.isAuthenticated).toBeFalsy();
  });

  test('logout_authenticatedUser_clearsSessionAndRedirects', async ({ page }) => {
    // 1. Navigate to login and log in
    await page.goto('/login');
    await page.getByLabel(/Email address/i).fill(testUser.email);
    await page.getByLabel(/^Password/i).fill(testUser.password);
    await page.getByTestId('login-submit-button').click();
    await page.waitForURL('**/dashboard');

    // 2. Click logout button in Navbar
    const logoutBtn = page.getByTestId('logout-button');
    await expect(logoutBtn).toBeVisible();
    await logoutBtn.click();

    // 3. Verify redirected to /login
    await page.waitForURL('**/login', { timeout: 10000 });
    await expect(page).toHaveURL(/\/login/);

    // 4. Verify Navbar is back to unauthenticated state
    await expect(page.getByTestId('nav-login-link')).toBeVisible();
    await expect(page.getByTestId('nav-register-link')).toBeVisible();
    await expect(page.queryByTestId('logout-button')).toBeNull();

    // 5. Verify localStorage is cleared
    const authStorage = await page.evaluate(() => localStorage.getItem('auth-storage'));
    const parsed = JSON.parse(authStorage || '{}');
    expect(parsed.state?.isAuthenticated).toBe(false);
    expect(parsed.state?.token).toBeNull();
  });
});
