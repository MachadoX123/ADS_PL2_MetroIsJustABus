import { randomUUID } from 'node:crypto';
import { expect, test } from '@playwright/test';

interface StaffTicketType {
  id: string;
  code: string;
  name: string;
  price: string;
  available: boolean;
}

const api = '/api/v1/ticketing/staff/ticket-types';

test('catalogue_staffEditsFromDashboard_publicCatalogueReflectsChanges', async ({ page, browser, request, baseURL }) => {
  await page.goto('/login');
  await page.getByLabel(/Email address/i).fill('staff@metroisjustabus.pt');
  await page.getByLabel(/^Password/i).fill('staff@metroisjustabus.pt');
  const [login] = await Promise.all([
    page.waitForResponse((response) =>
      new URL(response.url()).pathname === '/api/v1/auth/login' && response.request().method() === 'POST'),
    page.getByTestId('login-submit-button').click(),
  ]);
  expect(login.status()).toBe(200);
  const { token } = await login.json() as { token: string };
  const headers = { Authorization: `Bearer ${token}` };
  const entries = await request.get(api, { headers });
  expect(entries.status()).toBe(200);
  const types = await entries.json() as StaffTicketType[];
  expect(types).toHaveLength(4);
  const original = types.find((type) => type.code === 'TEN_JOURNEYS')!;
  expect(original).toBeTruthy();

  const path = `${api}/${original.id}`;
  const name = `RF050 Ten journeys ${randomUUID().slice(0, 8)}`;
  const passenger = await browser.newPage({ baseURL });

  async function save(regionName: string) {
    const [response] = await Promise.all([
      page.waitForResponse((res) => new URL(res.url()).pathname === path && res.request().method() === 'PATCH'),
      page.getByRole('region', { name: regionName }).getByRole('button', { name: 'Save changes' }).click(),
    ]);
    expect(response.status()).toBe(200);
    await expect(page.getByText('Ticket type saved.')).toBeVisible();
  }

  try {
    await page.getByTestId('staff-section-ticket-catalogue').click();
    await expect(page).toHaveURL(/\/staff\/ticket-catalogue$/);
    const editor = page.getByRole('region', { name: original.name });
    await editor.getByLabel('Ticket name').fill(name);
    await editor.getByLabel('Price (EUR)').fill('7.501');
    await editor.getByRole('button', { name: 'Save changes' }).click();
    await expect(editor.getByRole('alert')).toContainText('up to two decimal places');
    await editor.getByLabel('Price (EUR)').fill('7.50');
    await editor.getByLabel('Available for purchase').check();
    await save(original.name);

    await passenger.goto('/tickets/catalogue');
    await expect(passenger.getByRole('button', { name: `Buy ${name}` })).toBeVisible();
    await expect(passenger.getByText('€7.50', { exact: true })).toBeVisible();

    const updated = page.getByRole('region', { name });
    await updated.getByLabel('Available for purchase').uncheck();
    await save(name);
    await expect(updated.getByLabel('Available for purchase')).not.toBeChecked();
    await passenger.reload();
    await expect(passenger.getByRole('button', { name: /^Buy/ })).toHaveCount(3);
    await expect(passenger.getByRole('button', { name: `Buy ${name}` })).toHaveCount(0);
  } finally {
    await passenger.close();
    const { name: originalName, price, available } = original;
    const restored = await request.patch(path, { headers, data: { name: originalName, price, available } });
    expect(restored.status()).toBe(200);
  }
});
