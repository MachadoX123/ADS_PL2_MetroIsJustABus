import { test, expect } from '@playwright/test';

/**
 * E2E tests for subscription CRUD and notification inbox.
 * Requires the full Docker Compose stack to be running.
 */
test.describe('Notifications & Subscriptions', () => {
  test.beforeEach(async ({ page }) => {
    // Register and login a test passenger
    await page.goto('/register');
    const email = `e2e-${Date.now()}@test.pt`;
    await page.fill('input[type="email"]', email);
    await page.fill('input[type="password"]', 'Password123!');
    await page.click('button[type="submit"]');
    await page.waitForURL('/dashboard');
  });

  test('passenger can view subscriptions page', async ({ page }) => {
    await page.click('[data-testid="nav-subscriptions-link"]');
    await expect(page).toHaveURL('/subscriptions');
    await expect(page.locator('h1')).toContainText('My Subscriptions');
  });

  test('passenger can view notifications inbox', async ({ page }) => {
    await page.click('[data-testid="nav-notifications-link"]');
    await expect(page).toHaveURL('/notifications');
    await expect(page.locator('h1')).toContainText('Notifications');
  });

  test('unauthenticated user is redirected from /subscriptions', async ({ page }) => {
    await page.goto('/subscriptions');
    await expect(page).not.toHaveURL('/subscriptions');
  });

  test('passenger can create and cancel a line subscription (CRUD, RF-038/RF-040)', async ({ page }) => {
    await page.goto('/subscriptions');
    await expect(page.locator('h1')).toContainText('My Subscriptions');

    // Default target type is LINE: pick the first available line and subscribe
    const lineSelect = page.locator('select').nth(1);
    await lineSelect.selectOption({ index: 1 });
    const lineName = await lineSelect.locator('option:checked').innerText();
    await page.getByRole('button', { name: 'Subscribe' }).click();

    // Subscription appears in the list with the resolved line name
    const item = page.locator('li', { hasText: lineName });
    await expect(item).toBeVisible();
    await expect(item).toContainText('Line');

    // Subscribing again to the same target returns 409 and shows the error
    await lineSelect.selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Subscribe' }).click();
    await expect(page.locator('form')).toContainText(/already subscribed/i);

    // Cancel removes the subscription from the list
    await item.getByRole('button', { name: 'Cancel' }).click();
    await expect(item).toHaveCount(0);
  });

  test('passenger with no subscriptions sees the empty state', async ({ page }) => {
    await page.goto('/subscriptions');
    await expect(page.locator('h1')).toContainText('My Subscriptions');
    // Freshly registered passenger has no subscriptions yet
    await expect(page.locator('body')).toContainText(/no active subscriptions/i);
  });
});
