import React from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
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

function schedules(capacity: number) {
  return [{
    id: scheduleId, lineId, lineName: 'Red Line', name: 'Morning', dayOfWeek: 'MONDAY',
    operationalCondition: 'NORMAL', isActive: true, createdAt: timestamp, updatedAt: timestamp,
    plannedTrips: [{
      id: tripId, scheduleId, tripNumber: 'RF033', capacity, direction: 'OUTBOUND', createdAt: timestamp,
      updatedAt: timestamp, dailyOccurrences: [],
    }],
  }];
}

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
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
      return Promise.resolve(jsonResponse(schedules(capacity)));
    });
    vi.stubGlobal('fetch', fetchMock);
    renderSchedule();

    const input = await screen.findByRole('spinbutton', { name: 'Total capacity' });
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
    expect(fetchMock.mock.calls.filter(([url]) => url === `${schedulesPath}/full`)).toHaveLength(2);
  });

  it('saveCapacity_invalidInputOrRejectedRequest_preservesDisplayedCapacity', async () => {
    signIn('staff');
    const fetchMock = vi.fn((url: string, init: RequestInit) => Promise.resolve(
      init.method === 'PUT'
        ? jsonResponse({ error: { code: 'FORBIDDEN', message: 'Staff permission is required' } }, 403)
        : jsonResponse(schedules(32)),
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
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(schedules(32))));
    renderSchedule();

    expect(await screen.findByText('Capacity: 32 passengers')).toBeInTheDocument();
    expect(screen.queryByRole('spinbutton', { name: 'Total capacity' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Save capacity' })).not.toBeInTheDocument();
  });
});
