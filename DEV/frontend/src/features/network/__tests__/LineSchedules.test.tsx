import React from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuthStore } from '../../auth/useAuthStore';
import { LineSchedules } from '../LineSchedules';

const lineId = '660e8400-e29b-41d4-a716-446655440000';
const scheduleId = '770e8400-e29b-41d4-a716-446655440000';
const tripId = '880e8400-e29b-41d4-a716-446655440000';
const schedulesPath = `/api/v1/lines/${lineId}/schedules`;
const updatePath = `${schedulesPath}/${scheduleId}/planned-trips/${tripId}/capacity`;
const timestamp = '2026-11-27T00:00:00Z';
const today = '2026-07-11';
const tomorrow = '2026-07-12';
const yesterday = '2026-07-10';
const occupancyPath = `/api/v1/lines/${lineId}/trip-occupancy`;
const staffOccupancyPath = `/api/v1/lines/${lineId}/staff/trip-occupancy`;
const activeDisruptionsPath = '/api/v1/disruptions?status=ACTIVE';

function dateFromUrl(url: string) {
  return new URL(url, 'http://example.test').searchParams.get('serviceDate');
}

function occupancyResponse(url: string, capacity: number | null, count: number | null, staff = false) {
  const availableSeats = capacity !== null && count !== null ? Math.max(0, capacity - count) : null;
  return jsonResponse({
    serviceDate: dateFromUrl(url),
    trips: [{
      plannedTripId: tripId,
      capacity,
      availableSeats,
      full: availableSeats === null ? null : availableSeats === 0,
      ...(staff ? { occupancy: count } : {}),
    }],
  });
}

function schedules(capacity: number, operationalState = 'NORMAL') {
  return [{
    id: scheduleId, lineId, lineName: 'Red Line', name: 'Morning', dayOfWeek: 'MONDAY',
    operationalCondition: 'NORMAL', operationalState, isActive: true, createdAt: timestamp, updatedAt: timestamp,
    plannedTrips: [{
      id: tripId, scheduleId, tripNumber: 'RF033', capacity, direction: 'OUTBOUND', createdAt: timestamp,
      updatedAt: timestamp, operationalState, dailyOccurrences: [],
    }],
  }];
}

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

function scheduleResponse(url: string, capacity: number) {
  return jsonResponse(url === activeDisruptionsPath ? [] : schedules(capacity));
}

function signIn(role: 'staff' | 'passenger') {
  useAuthStore.getState().setAuth('mock-token', {
    id: '990e8400-e29b-41d4-a716-446655440000',
    name: 'Fixture user',
    email: 'fixture@example.test',
    role,
    createdAt: timestamp,
  });
}

function renderSchedule() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <LineSchedules lineId={lineId} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('Planned trip capacity (RF-033)', () => {
  beforeEach(() => {
    useAuthStore.getState().logout();
    localStorage.clear();
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('saveCapacity_staffSubmitsCapacity_preventsDuplicateAndRefreshesSchedule', async () => {
    signIn('staff');
    let capacity = 0;
    let completeUpdate: ((response: Response) => void) | undefined;
    const fetchMock = vi.fn((url: string, init: RequestInit) => {
      if (init.method === 'PUT') {
        return new Promise<Response>((resolve) => { completeUpdate = resolve; });
      }
      if (url.startsWith(staffOccupancyPath)) {
        return Promise.resolve(occupancyResponse(url, capacity || null, 1, true));
      }
      return Promise.resolve(scheduleResponse(url, capacity));
    });
    vi.stubGlobal('fetch', fetchMock);
    renderSchedule();

    const input = await screen.findByRole('spinbutton', { name: 'Total capacity' });
    expect(await screen.findByText('Accepted validations: 1')).toBeInTheDocument();
    fireEvent.change(input, { target: { value: '48' } });
    const submit = screen.getByRole('button', { name: 'Save capacity' });
    fireEvent.click(submit);
    await waitFor(() => expect(submit).toBeDisabled());
    fireEvent.click(submit);
    const updates = fetchMock.mock.calls.filter(([, request]) => request.method === 'PUT');
    expect(updates).toHaveLength(1);
    expect(updates[0]?.[0]).toBe(updatePath);
    expect(new Headers(updates[0]?.[1].headers).get('Authorization')).toBe('Bearer mock-token');
    expect(updates[0]?.[1].body).toBe('{"capacity":48}');

    capacity = 48;
    completeUpdate?.(jsonResponse({ plannedTripId: tripId, capacity }));
    expect(await screen.findByRole('status')).toHaveTextContent('Capacity saved.');
    expect(screen.getByText('Capacity: 48 passengers')).toBeInTheDocument();
    expect(screen.getByText('Available seats: 47')).toBeInTheDocument();
    expect(fetchMock.mock.calls.filter(([url]) => url.startsWith(staffOccupancyPath))).toHaveLength(2);
    expect(fetchMock.mock.calls.filter(([url]) => url === `${schedulesPath}/full`)).toHaveLength(2);
  });

  it('saveCapacity_invalidInputOrRejectedRequest_preservesDisplayedCapacity', async () => {
    signIn('staff');
    const fetchMock = vi.fn((url: string, init: RequestInit) => Promise.resolve(
      init.method === 'PUT'
        ? jsonResponse({ error: { code: 'FORBIDDEN', message: 'Staff permission is required' } }, 403)
        : url.startsWith(staffOccupancyPath)
          ? occupancyResponse(url, 32, 0, true)
          : scheduleResponse(url, 32),
    ));
    vi.stubGlobal('fetch', fetchMock);
    renderSchedule();

    const input = await screen.findByRole('spinbutton', { name: 'Total capacity' });
    fireEvent.change(input, { target: { value: '1.5' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save capacity' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Enter a whole number');
    expect(fetchMock.mock.calls.filter(([, request]) => request.method === 'PUT')).toHaveLength(0);

    fireEvent.change(input, { target: { value: '48' } });
    fireEvent.click(screen.getByRole('button', { name: 'Save capacity' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Staff permission is required');
    expect(screen.getByText('Capacity: 32 passengers')).toBeInTheDocument();
  });

  it.each(['visitor', 'passenger'] as const)('render_nonStaff_hidesCapacityEditor (%s)', async (role) => {
    if (role === 'passenger') signIn(role);
    vi.stubGlobal('fetch', vi.fn((url: string) => Promise.resolve(
      url.startsWith(occupancyPath) ? occupancyResponse(url, 32, null) : scheduleResponse(url, 32),
    )));
    renderSchedule();

    expect(await screen.findByText('Capacity: 32 passengers')).toBeInTheDocument();
    expect(screen.queryByRole('spinbutton', { name: 'Total capacity' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Save capacity' })).not.toBeInTheDocument();
  });
});

describe('Trip occupancy consultation (RF-037)', () => {
  beforeEach(() => {
    useAuthStore.getState().logout();
    localStorage.clear();
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-07-10T23:30:00Z'));
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  it('readOccupancy_publicChangesDateAndRefreshes_showsOnlyAvailability', async () => {
    let count = 0;
    const fetchMock = vi.fn((url: string, _init: RequestInit) => Promise.resolve(
      url.startsWith(occupancyPath)
        ? occupancyResponse(url, 1, dateFromUrl(url) === today ? count : null, true)
        : scheduleResponse(url, 1),
    ));
    vi.stubGlobal('fetch', fetchMock);
    renderSchedule();

    const input = await screen.findByLabelText('Service date');
    expect(input).toHaveValue(today);
    expect(input).toHaveAttribute('min', today);
    expect(await screen.findByText('Available seats: 1')).toBeInTheDocument();
    expect(screen.queryByText(/Accepted validations/)).not.toBeInTheDocument();

    fireEvent.change(input, { target: { value: yesterday } });
    expect(input).toHaveValue(today);
    fireEvent.change(input, { target: { value: tomorrow } });
    expect(await screen.findByText('Occupancy unavailable for this date.')).toBeInTheDocument();
    expect(screen.getByText('Capacity: 1 passenger')).toBeInTheDocument();
    expect(screen.queryByText('Available seats: 1')).not.toBeInTheDocument();
    fireEvent.change(input, { target: { value: today } });
    expect(await screen.findByText('Available seats: 1')).toBeInTheDocument();
    const refresh = await screen.findByRole('button', { name: 'Refresh occupancy' });

    count = 2;
    fireEvent.click(refresh);
    expect(await screen.findByText('Full')).toBeInTheDocument();
    expect(screen.getByText('Available seats: 0')).toBeInTheDocument();
    expect(screen.queryByText(/Accepted validations/)).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.filter(([url]) => dateFromUrl(url) === yesterday)).toHaveLength(0);
    expect(fetchMock.mock.calls.every(([, init]) => !new Headers(init.headers).has('Authorization'))).toBe(true);
  });

  it('readOccupancy_staffSignsOutOnPastDate_resetsToPublicDateAndHidesExactCount', async () => {
    signIn('staff');
    const fetchMock = vi.fn((url: string, _init: RequestInit) => {
      if (url.startsWith(staffOccupancyPath)) {
        return Promise.resolve(occupancyResponse(url, null, dateFromUrl(url) === yesterday ? 3 : 0, true));
      }
      return Promise.resolve(url.startsWith(occupancyPath)
        ? occupancyResponse(url, null, null)
        : scheduleResponse(url, 0));
    });
    vi.stubGlobal('fetch', fetchMock);
    renderSchedule();

    const input = await screen.findByLabelText('Service date');
    expect(await screen.findByText('Accepted validations: 0')).toBeInTheDocument();
    expect(screen.getByText('Capacity not configured')).toBeInTheDocument();
    fireEvent.change(input, { target: { value: yesterday } });
    expect(await screen.findByText('Accepted validations: 3')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url, init]) => url.startsWith(staffOccupancyPath)
      && dateFromUrl(url) === yesterday && new Headers(init.headers).get('Authorization') === 'Bearer mock-token'))
      .toBe(true);

    act(() => useAuthStore.getState().logout());
    expect(input).toHaveValue(today);
    expect(screen.queryByText(/Accepted validations/)).not.toBeInTheDocument();
    expect(await screen.findByText('Occupancy unavailable for this date.')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => url.startsWith(occupancyPath) && dateFromUrl(url) === today))
      .toBe(true);
  });

  it('readOccupancy_failedRequest_keepsSchedulesVisibleAndAllowsRetry', async () => {
    let failed = true;
    vi.stubGlobal('fetch', vi.fn((url: string) => {
      if (url.startsWith(occupancyPath)) {
        return Promise.resolve(failed ? jsonResponse({}, 503) : occupancyResponse(url, 10, 4));
      }
      return Promise.resolve(scheduleResponse(url, 10));
    }));
    renderSchedule();

    expect(await screen.findByRole('alert')).toHaveTextContent('Occupancy could not be loaded');
    expect(screen.getByRole('heading', { name: 'Trip #RF033 (OUTBOUND)' })).toBeInTheDocument();
    expect(screen.getByText('Capacity: 10 passengers')).toBeInTheDocument();
    failed = false;
    fireEvent.click(screen.getByRole('button', { name: 'Refresh occupancy' }));
    expect(await screen.findByText('Available seats: 6')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('readOccupancy_activeDisruption_displaysOperationalStateAndAvailability', async () => {
    vi.stubGlobal('fetch', vi.fn(async (url: string) => {
      if (url === activeDisruptionsPath) {
        return jsonResponse([{
          id: '550e8400-e29b-41d4-a716-446655440000',
          type: 'DELAY', scopeType: 'LINE', lineId, lineName: 'Red Line',
          message: 'Delay on the Red Line', status: 'ACTIVE',
          stopIds: null, stopNames: null, plannedTripId: null, plannedTripLabel: null,
          startTime: null, endTime: null, resolvedAt: null, createdBy: tripId,
          createdAt: timestamp, updatedAt: timestamp,
        }]);
      }
      if (url.startsWith(occupancyPath)) return occupancyResponse(url, 10, 4);
      return jsonResponse(schedules(10, 'DELAYED'));
    }));
    renderSchedule();

    expect(await screen.findByTestId('active-disruptions-banner')).toHaveTextContent('Delay on the Red Line');
    expect(screen.getAllByTestId('operational-state-badge')).toHaveLength(2);
    expect(await screen.findByText('Available seats: 6')).toBeInTheDocument();
  });
});
