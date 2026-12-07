import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, expect, it, vi } from 'vitest';
import { useAuthStore } from '../../../auth/useAuthStore';
import * as ticketing from '../../../ticketing/ticketingApi';
import { staffNetworkApi } from '../../network/staffNetworkApi';
import { staffTimetableApi } from '../../timetable/staffTimetableApi';
import { StaffValidationActivityPage } from '../StaffValidationActivityPage';

vi.mock('../../../ticketing/ticketingApi', async (importOriginal) => ({
  ...await importOriginal<typeof ticketing>(),
  getValidationActivity: vi.fn(),
  getStaffTicketCatalogue: vi.fn(),
}));
vi.mock('../../network/staffNetworkApi', () => ({ staffNetworkApi: { listLines: vi.fn() } }));
vi.mock('../../timetable/staffTimetableApi', () => ({ staffTimetableApi: { listLineTrips: vi.fn() } }));

const lineId = 'c61bb8d1-ca9c-455a-b575-178536637247';
const otherLineId = 'b611e0a6-95f8-405e-85ae-18b5f874d163';
const plannedTripId = '6f37f190-5867-4288-b12e-2950ab69bdc4';
const ticketTypeId = 'f115e710-9b9d-4c54-8232-2ba09444f47d';
const emptyReport = { items: [], page: 0, size: 50, totalValidations: 0, distinctTickets: 0 };
const item = {
  validationId: '4a77c661-bd62-45b0-a131-154a4652d218',
  validatedAt: '2026-03-29T01:00:00Z',
  serviceDate: '2026-03-29',
  plannedTripId,
  ticketTypeId,
  ticketTypeCode: 'TEN_JOURNEYS',
  ticketTypeName: 'Ten journeys',
};

function renderReport() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter><StaffValidationActivityPage /></MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.resetAllMocks();
  useAuthStore.getState().setAuth('staff-token', {
    id: '90d55c65-ab5e-4312-a502-761a047ee977',
    name: 'Report Operator',
    email: 'staff@example.test',
    role: 'staff',
    createdAt: '2026-03-27T00:00:00Z',
  });
  vi.mocked(staffNetworkApi.listLines).mockResolvedValue([
    { id: lineId, name: 'Historic line', isActive: false, description: null },
    { id: otherLineId, name: 'Other line', isActive: true, description: null },
  ]);
  vi.mocked(staffTimetableApi.listLineTrips).mockImplementation(async (_token, id) =>
    id === lineId ? [{ id: plannedTripId, label: 'Historic trip', isActive: false }] : []);
  vi.mocked(ticketing.getStaffTicketCatalogue).mockResolvedValue([{
    id: ticketTypeId, code: 'TEN_JOURNEYS', name: 'Ten journeys', journeyLimit: 10,
    price: '2.00', currency: 'EUR', validityPolicy: 'FIRST_ACCEPTED_VALIDATION', available: true,
  }]);
});

it('applyFilters_historicalTripAndNewLine_appliesUtcFiltersAndResetsPageAndTrip', async () => {
  vi.mocked(ticketing.getValidationActivity).mockImplementation(async (_token, filters) => ({
    items: [item],
    page: filters.page ?? 0,
    size: 50,
    totalValidations: filters.lineId ? 1 : 51,
    distinctTickets: filters.lineId ? 1 : 32,
  }));
  renderReport();
  fireEvent.click(await screen.findByRole('button', { name: 'Next page' }));
  expect(await screen.findByText('Page 2 of 2')).toBeVisible();

  fireEvent.change(screen.getByLabelText('From date'), { target: { value: '2026-03-29' } });
  fireEvent.change(screen.getByLabelText('To date'), { target: { value: '2026-03-29' } });
  fireEvent.change(screen.getByLabelText('Line'), { target: { value: lineId } });
  expect(await screen.findByRole('option', { name: 'Historic trip (inactive)' })).toBeVisible();
  fireEvent.change(screen.getByLabelText('Planned trip'), { target: { value: plannedTripId } });
  fireEvent.change(screen.getByLabelText('Ticket type'), { target: { value: ticketTypeId } });
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }));
  await waitFor(() => expect(ticketing.getValidationActivity).toHaveBeenLastCalledWith('staff-token', {
    from: '2026-03-29T00:00:00.000Z', to: '2026-03-29T23:00:00.000Z',
    lineId, plannedTripId, ticketTypeId, page: 0,
  }, expect.any(AbortSignal)));
  expect(await screen.findByRole('cell', { name: 'Historic trip' })).toBeVisible();

  fireEvent.change(screen.getByLabelText('Line'), { target: { value: otherLineId } });
  expect(screen.getByLabelText('Planned trip')).toHaveValue('');
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }));
  await waitFor(() => expect(ticketing.getValidationActivity).toHaveBeenLastCalledWith('staff-token',
    expect.objectContaining({ lineId: otherLineId, plannedTripId: '', page: 0 }), expect.any(AbortSignal)));
});

it('applyFilters_reversedDates_keepsThePreviousReport', async () => {
  vi.mocked(ticketing.getValidationActivity).mockResolvedValue(emptyReport);
  renderReport();
  await screen.findByText('No accepted validations match these filters.');
  fireEvent.change(screen.getByLabelText('From date'), { target: { value: '2026-04-01' } });
  fireEvent.change(screen.getByLabelText('To date'), { target: { value: '2026-03-29' } });
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }));
  expect(screen.getByRole('alert')).toHaveTextContent('Choose a valid date range');
  expect(ticketing.getValidationActivity).toHaveBeenCalledTimes(1);
});

it('retryReport_dependencyFailure_recoversToAnEmptyResult', async () => {
  vi.mocked(ticketing.getValidationActivity)
    .mockRejectedValueOnce(new ticketing.TicketingApiError('LINE_LOOKUP_UNAVAILABLE', 'Line lookup unavailable.', 503))
    .mockResolvedValueOnce(emptyReport);
  renderReport();
  expect(await screen.findByRole('alert')).toHaveTextContent('Line lookup unavailable.');
  fireEvent.click(screen.getByRole('button', { name: 'Retry report' }));
  expect(await screen.findByText('No accepted validations match these filters.')).toBeVisible();
  expect(screen.getAllByText('0')).toHaveLength(2);
});
