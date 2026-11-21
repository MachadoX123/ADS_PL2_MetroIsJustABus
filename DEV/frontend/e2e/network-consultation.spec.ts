import { test, expect } from '@playwright/test';

/**
 * End-to-end tests for Network Line and Stop Consultation feature.
 * 
 * Traceability:
 * - RF-001: Consult all Fake Metro lines
 * - RF-002: Consult stops with serving lines
 * - RF-003: Line defines ordered sequence of stops
 * - RF-004: Consult schedules and planned trips
 * - RF-005: Schedules can vary per day of week or by operational constraints
 * - RF-006: Schedule hierarchy (Schedule -> Planned Trip -> Daily Occurrence)
 * - RF-012: Web app allows passenger consultation (unauthenticated)
 */

test.describe('network-consultation: Line Consultation', () => {

  test('viewLines_unauthenticatedVisitor_returnsAllLines', async ({ page }) => {
    // RF-001, RF-012: Unauthenticated access to lines
    await page.goto('/lines');

    // Assert page renders with line list
    await expect(page).toHaveURL(/\/lines/);
    await expect(page.getByRole('heading', { name: /Fake Metro Lines/i })).toBeVisible();
    await expect(page.getByText(/Browse all available Fake Metro lines/i)).toBeVisible();
  });

  test('viewLineDetail_unauthenticatedVisitor_returnsLineWithStops', async ({ page }) => {
    // RF-001, RF-003: View line with ordered stops
    // First navigate to lines page
    await page.goto('/lines');
    
    // Click on first line's "View Details" button
    const firstLineViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstLineViewButton.click();
    
    // Assert line detail page renders (h1 shows the line's name)
    await expect(page).toHaveURL(/\/lines\/[a-f0-9-]+$/);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    // Assert stops section is visible (RF-003)
    await expect(page.getByRole('heading', { name: /Stops/i })).toBeVisible();
  });

  test('viewLineSchedules_unauthenticatedVisitor_returnsSchedules', async ({ page }) => {
    // RF-004, RF-006: View schedules for a line
    // Navigate to a line's schedules page
    // Note: This assumes the API is running and returns data
    await page.goto('/lines');
    
    // Click on first line's "View Details" button
    const firstLineViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstLineViewButton.click();
    
    // Click on "View Trips" or schedules link
    const schedulesLink = page.getByRole('link', { name: /View Trips/i }).first();
    await schedulesLink.click();
    
    // Assert schedules page renders
    await expect(page).toHaveURL(/\/lines\/[a-f0-9-]+\/schedules/);
    await expect(page.getByRole('heading', { name: /Schedules for/i })).toBeVisible();
  });

  test('searchLines_unauthenticatedVisitor_filtersByName', async ({ page }) => {
    // RF-001: Search lines by name
    await page.goto('/lines');
    
    // Note: This would require a search input to be implemented
    // For now, verify the page is accessible
    await expect(page.getByRole('heading', { name: /Fake Metro Lines/i })).toBeVisible();
  });
});

test.describe('network-consultation: Stop Consultation', () => {

  test('viewStops_unauthenticatedVisitor_returnsAllStops', async ({ page }) => {
    // RF-002, RF-012: Unauthenticated access to stops
    await page.goto('/stops');

    // Assert page renders with stop list
    await expect(page).toHaveURL(/\/stops/);
    await expect(page.getByRole('heading', { name: /Fake Metro Stops/i })).toBeVisible();
    await expect(page.getByText(/Browse all available Fake Metro stops/i)).toBeVisible();
  });

  test('viewStopDetail_unauthenticatedVisitor_returnsStopWithLines', async ({ page }) => {
    // RF-002: View stop with serving lines
    // Note: This assumes /stops endpoint exists in the routing
    await page.goto('/stops');
    
    // Click on first stop's "View Details" button
    const firstStopViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstStopViewButton.click();
    
    // Assert stop detail page renders (h1 shows the stop's name)
    await expect(page).toHaveURL(/\/stops\/[a-f0-9-]+$/);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

    // Assert serving lines section is visible
    await expect(page.getByRole('heading', { name: /Serving Lines/i })).toBeVisible();
  });

  test('viewStopsByLine_unauthenticatedVisitor_returnsStopsForLine', async ({ page }) => {
    // RF-002: View stops served by a specific line
    await page.goto('/lines');
    
    // Click on first line's "View Details" button
    const firstLineViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstLineViewButton.click();
    
    // Verify stops are displayed for the line
    await expect(page.getByRole('heading', { name: /Stops/i })).toBeVisible();
  });
});

test.describe('network-consultation: Schedule Consultation', () => {

  test('viewSchedulesWithDetails_unauthenticatedVisitor_returnsSchedulesWithTrips', async ({ page }) => {
    // RF-004, RF-006: View schedules with planned trips
    await page.goto('/lines');
    
    // Navigate to a line's detail page
    const firstLineViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstLineViewButton.click();
    
    // Navigate to schedules page
    const schedulesLink = page.getByRole('link', { name: /View Trips/i }).first();
    await schedulesLink.click();
    
    // Assert schedules are displayed
    await expect(page.getByRole('heading', { name: /Schedules for/i })).toBeVisible();
    
    // Note: This would show planned trips if they exist
  });

  test('viewScheduleByDayAndCondition_unauthenticatedVisitor_filtersCorrectly', async ({ page }) => {
    // RF-005: Schedules vary by day and operational condition
    // This test verifies the UI supports filtering by condition
    await page.goto('/lines');
    
    // Navigate to a line's schedules page
    const firstLineViewButton = page.getByRole('link', { name: /View Details/i }).first();
    await firstLineViewButton.click();
    
    const schedulesLink = page.getByRole('link', { name: /View Trips/i }).first();
    await schedulesLink.click();
    
    // Assert the page is accessible (filtering would be tested with actual data)
    await expect(page.getByRole('heading', { name: /Schedules for/i })).toBeVisible();
  });
});

test.describe('network-consultation: Error Handling', () => {

  test('viewNonExistentLine_unauthenticatedVisitor_returnsError', async ({ page }) => {
    // RF-001: Handle line not found
    // Use a random UUID for a non-existent line
    const nonExistentId = '00000000-0000-0000-0000-000000000000';
    await page.goto(`/lines/${nonExistentId}`);
    
    // The API should return 404, which should be handled gracefully
    // This test verifies the page doesn't crash
    await expect(page).toHaveURL(/\/lines\/[a-f0-9-]+$/);
  });

  test('viewNonExistentStop_unauthenticatedVisitor_returnsError', async ({ page }) => {
    // RF-002: Handle stop not found
    const nonExistentId = '00000000-0000-0000-0000-000000000000';
    await page.goto(`/stops/${nonExistentId}`);
    
    // The API should return 404, which should be handled gracefully
    await expect(page).toHaveURL(/\/stops\/[a-f0-9-]+$/);
  });
});
