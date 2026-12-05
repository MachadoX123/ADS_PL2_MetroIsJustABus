import { fireEvent, render, screen, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, expect, it, vi } from 'vitest';
import { useAuthStore } from '../../auth/useAuthStore';
import * as api from '../../ticketing/ticketingApi';
import { ticketCatalogueKey } from '../../ticketing/ticketingHooks';
import { StaffTicketCataloguePage } from '../catalogue/StaffTicketCataloguePage';

vi.mock('../../ticketing/ticketingApi', async (importOriginal) => ({
  ...await importOriginal<typeof api>(),
  getStaffTicketCatalogue: vi.fn(),
  updateStaffTicketType: vi.fn(),
}));

const ticketType = {
  id: '00000000-0000-4000-8000-000000000101',
  code: 'SINGLE_JOURNEY',
  name: 'Single journey',
  price: '1.00',
  currency: 'EUR',
  journeyLimit: 1,
  validityPolicy: 'PER_JOURNEY',
  available: false,
};

beforeEach(() => {
  vi.resetAllMocks();
  useAuthStore.getState().setAuth('staff-token', {
    id: 'a0e8400e-29b4-41d4-a716-446655440099',
    email: 'staff@example.com',
    name: 'Staff Operator',
    role: 'staff',
    createdAt: '2026-11-28T18:00:00Z',
  });
  vi.mocked(api.getStaffTicketCatalogue).mockResolvedValue([ticketType]);
});

it('saveTicketType_serverRejectsEdit_keepsFieldsAndAppliesSuccessfulRetry', async () => {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  client.setQueryData(ticketCatalogueKey, [ticketType]);
  vi.mocked(api.updateStaffTicketType)
    .mockRejectedValueOnce(new api.TicketingApiError('VALIDATION_ERROR', 'Could not save this fare.', 400))
    .mockResolvedValueOnce({ ...ticketType, price: '1.80', available: true });

  render(
    <QueryClientProvider client={client}>
      <MemoryRouter>
        <StaffTicketCataloguePage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
  const editor = within(await screen.findByRole('region', { name: ticketType.name }));
  const price = editor.getByLabelText('Price (EUR)');
  const available = editor.getByRole('checkbox', { name: 'Available for purchase' });
  const save = editor.getByRole('button', { name: 'Save changes' });
  expect(available).not.toBeChecked();
  fireEvent.change(price, { target: { value: '1.801' } });
  fireEvent.click(save);
  expect(editor.getByRole('alert')).toHaveTextContent('up to two decimal places');
  expect(api.updateStaffTicketType).not.toHaveBeenCalled();

  fireEvent.change(price, { target: { value: '1.80' } });
  fireEvent.click(available);
  fireEvent.click(save);
  expect(await screen.findByText('Could not save this fare.')).toBeInTheDocument();
  expect(price).toHaveValue('1.80');
  expect(available).toBeChecked();
  fireEvent.click(save);

  expect(await screen.findByText('Ticket type saved.')).toBeInTheDocument();
  expect(api.updateStaffTicketType).toHaveBeenLastCalledWith('staff-token', ticketType.id, {
    price: '1.80', available: true,
  });
  expect(save).toBeDisabled();
  expect(client.getQueryState(ticketCatalogueKey)?.isInvalidated).toBe(true);
});
