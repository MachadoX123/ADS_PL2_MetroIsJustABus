import { test, expect } from '@playwright/test';

/**
 * E2E tests for subscription CRUD and notification inbox.
 * Requires the full Docker Compose stack to be running.
 */
test.describe('Notifications & Subscriptions (authenticated passenger)', () => {
  test.beforeEach(async ({ page }) => {
    // Register a fresh passenger account (name field is present in the form)
    await page.goto('/register');
    const email = `e2e-${Date.now()}@test.pt`;
    await page.fill('input[type="email"]', email);
    await page.fill('input[type="password"]', 'Password123!');
    await page.fill('input#name', 'E2E Tester');
    await page.click('button[type="submit"]');
    // Registration redirects to /lines (see Register.tsx onSuccessNavigate)
    await page.waitForURL('/lines');
    // Navbar should now show authenticated links
    await expect(page.locator('[data-testid="nav-notifications-link"]')).toBeVisible();
  });

  test('passenger can view subscriptions page', async ({ page }) => {
    await page.click('[data-testid="nav-subscriptions-link"]');
    await expect(page).toHaveURL('/subscriptions');
    await expect(page.locator('h1')).toContainText('My Subscriptions');
  });

  test('passenger can create a line subscription via dropdown', async ({ page }) => {
    await page.click('[data-testid="nav-subscriptions-link"]');
    await expect(page).toHaveURL('/subscriptions');
    // Target type defaults to LINE; pick the first line from the dropdown
    await page.locator('select').nth(1).selectOption({ index: 1 });
    await page.click('button[type="submit"]');
    // Subscription should appear in the list
    await expect(page.locator('ul li')).toHaveCount(1);
  });

  test('passenger can cancel a subscription', async ({ page }) => {
    await page.click('[data-testid="nav-subscriptions-link"]');
    await page.locator('select').nth(1).selectOption({ index: 1 });
    await page.click('button[type="submit"]');
    await expect(page.locator('ul li')).toHaveCount(1);
    await page.click('button:has-text("Cancel")');
    await expect(page.locator('text=You have no active subscriptions.')).toBeVisible();
  });

  test('passenger can view notifications inbox', async ({ page }) => {
    await page.click('[data-testid="nav-notifications-link"]');
    await expect(page).toHaveURL('/notifications');
    await expect(page.locator('h1')).toContainText('Notifications');
  });
});

test.describe('Notifications & Subscriptions (unauthenticated)', () => {
  test('unauthenticated user is redirected from /subscriptions to /login', async ({ page }) => {
    await page.goto('/subscriptions');
    await expect(page).toHaveURL(/\/login/);
  });

  test('unauthenticated user is redirected from /notifications to /login', async ({ page }) => {
    await page.goto('/notifications');
    await expect(page).toHaveURL(/\/login/);
  });
});
