import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Subscriptions } from '../Subscriptions';
import * as notifHooks from '../../features/notifications/api/useNotificationsApi';
import * as linesApi from '../../features/network/useLinesApi';
import * as stopsApi from '../../features/network/useStopsApi';
import * as schedulesApi from '../../features/network/useSchedulesApi';

vi.mock('../../features/notifications/api/useNotificationsApi');
vi.mock('../../features/network/useLinesApi');
vi.mock('../../features/network/useStopsApi');
vi.mock('../../features/network/useSchedulesApi');

const lineId = '660e8400-e29b-41d4-a716-446655440000';
const subId = '770e8400-e29b-41d4-a716-446655440000';
const tripId = '880e8400-e29b-41d4-a716-446655440000';
const tripSubId = '990e8400-e29b-41d4-a716-446655440001';

const line = { id: lineId, name: 'Red Line' };
const trip = {
  id: tripId,
  scheduleId: 'aa0e8400-e29b-41d4-a716-446655440000',
  tripNumber: 'RF033',
  capacity: 40,
  direction: 'OUTBOUND',
  createdAt: '2026-12-01T10:00:00Z',
  updatedAt: '2026-12-01T10:00:00Z',
};
const subscription = {
  id: subId,
  passengerId: '990e8400-e29b-41d4-a716-446655440000',
  targetType: 'LINE' as const,
  targetId: lineId,
  occurrenceDate: null,
  active: true,
  createdAt: '2026-12-01T10:00:00Z',
};
const tripSubscription = {
  id: tripSubId,
  passengerId: '990e8400-e29b-41d4-a716-446655440000',
  targetType: 'TRIP' as const,
  targetId: tripId,
  occurrenceDate: null,
  active: true,
  createdAt: '2026-12-01T10:00:00Z',
};

const createMutate = vi.fn();
const cancelMutate = vi.fn();

function mockHooks(subscriptions: unknown[] = [subscription]) {
  vi.mocked(notifHooks.useSubscriptions).mockReturnValue({
    data: subscriptions, isLoading: false, error: null,
  } as never);
  vi.mocked(notifHooks.useCreateSubscription).mockReturnValue({
    mutate: createMutate, isPending: false, isError: false, error: null,
  } as never);
  vi.mocked(notifHooks.useCancelSubscription).mockReturnValue({
    mutate: cancelMutate, isPending: false, isError: false, error: null,
  } as never);
  vi.mocked(linesApi.useAllLines).mockReturnValue({ data: [line] } as never);
  vi.mocked(stopsApi.useAllStops).mockReturnValue({ data: [] } as never);
  vi.mocked(stopsApi.useStopsByLineId).mockReturnValue({ data: [] } as never);
  vi.mocked(schedulesApi.useSchedulesByLineIdWithDetails).mockReturnValue({ data: [] } as never);
  vi.mocked(schedulesApi.useAllPlannedTrips).mockReturnValue({ data: [trip] } as never);
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <Subscriptions />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Subscriptions page (RF-038, RF-039, RF-040, task 7.2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockHooks();
  });

  it('render_withSubscriptions_displaysListWithResolvedLineName', () => {
    renderPage();

    expect(screen.getByRole('heading', { name: /My Subscriptions/i })).toBeInTheDocument();
    // "Line"/"Red Line" appear both in the form selects and in the subscription list item
    expect(screen.getAllByText('Line').length).toBeGreaterThan(0);
    expect(screen.getAllByText('Red Line').length).toBeGreaterThan(0);
    expect(screen.getByRole('button', { name: /Cancel/i })).toBeInTheDocument();
  });

  it('render_noSubscriptions_displaysEmptyMessage', () => {
    mockHooks([]);
    renderPage();

    expect(screen.getByText(/You have no active subscriptions/i)).toBeInTheDocument();
  });

  it('submit_lineSelected_callsCreateMutationWithLineTarget', () => {
    renderPage();

    // First combobox is the target type, second is the line selector (LINE is the default type)
    fireEvent.change(screen.getAllByRole('combobox')[1], { target: { value: lineId } });
    fireEvent.click(screen.getByRole('button', { name: /Subscribe/i }));

    expect(createMutate).toHaveBeenCalledWith({
      targetType: 'LINE',
      targetId: lineId,
      occurrenceDate: undefined,
    });
  });

  it('click_cancel_callsCancelMutationWithSubscriptionId', () => {
    renderPage();

    fireEvent.click(screen.getByRole('button', { name: /Cancel/i }));

    expect(cancelMutate).toHaveBeenCalledWith(subId);
  });

  it('render_tripSubscription_displaysTripLabelNotUuid', () => {
    mockHooks([tripSubscription]);
    renderPage();

    expect(screen.getByText('Trip RF033 (OUTBOUND)')).toBeInTheDocument();
    expect(screen.queryByText(tripId)).not.toBeInTheDocument();
  });
});
