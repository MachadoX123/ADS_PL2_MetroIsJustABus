import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, expect, it, vi } from 'vitest';
import { useAuthStore } from '../../../auth/useAuthStore';
import { StaffNetworkPage } from '../StaffNetworkPage';

afterEach(() => {
  cleanup();
  useAuthStore.getState().logout();
  vi.unstubAllGlobals();
});

it('saveRoute_activeTripConflict_showsAffectedTripAndRetainsDraft', async () => {
  const lineId = 'c0e8400e-29b4-41d4-a716-446655440001';
  const scheduleId = 'c0e8400e-29b4-41d4-a716-446655440002';
  const tripId = 'c0e8400e-29b4-41d4-a716-446655440003';
  const firstStopId = 'c0e8400e-29b4-41d4-a716-446655440004';
  const secondStopId = 'c0e8400e-29b4-41d4-a716-446655440005';
  const stops = [
    { id: firstStopId, name: 'Central', description: null, isActive: true, latitude: 38.72, longitude: -9.15 },
    { id: secondStopId, name: 'Terminal', description: null, isActive: true, latitude: 38.74, longitude: -9.14 },
  ];
  useAuthStore.getState().setAuth('test-staff-token', {
    id: 'c0e8400e-29b4-41d4-a716-446655440006',
    email: 'staff@example.test',
    name: 'Staff',
    role: 'staff',
    createdAt: '2026-12-05T12:00:00Z',
  });

  const linesPath = '/api/v1/staff/lines';
  const routePath = `${linesPath}/${lineId}/stops`;
  const fetchResponse = vi.fn(async (path: string, options?: RequestInit) => {
    if (path === linesPath) {
      return Response.json([{ id: lineId, name: 'Red line', description: null, isActive: true }]);
    }
    if (path === '/api/v1/staff/stops') return Response.json(stops);
    if (path === routePath && options?.method === 'PUT') {
      return Response.json({
        error: {
          code: 'ROUTE_TRIP_CONFLICT',
          message: 'Adjust or deactivate the affected trips first.',
          details: { conflictingTrips: [{ id: tripId, scheduleId, tripNumber: 'R-218' }] },
        },
      }, { status: 409 });
    }
    if (path === routePath) {
      return Response.json(stops.map((stop, index) => ({
        stopId: stop.id,
        stopName: stop.name,
        sequenceNumber: index + 1,
      })));
    }
    throw new Error(`Unexpected request for ${path}`);
  });
  vi.stubGlobal('fetch', fetchResponse);

  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter><StaffNetworkPage /></MemoryRouter>
    </QueryClientProvider>,
  );
  fireEvent.click(await screen.findByRole('button', { name: 'Red line Active' }));
  fireEvent.click(await screen.findByRole('button', { name: 'Move Terminal up' }));
  fireEvent.click(screen.getByRole('button', { name: 'Save route' }));

  expect(await screen.findByRole('alert')).toHaveTextContent('Adjust or deactivate the affected trips first.');
  expect(screen.getByRole('link', { name: 'Trip R-218' }))
    .toHaveAttribute('href', `/staff/schedules?lineId=${lineId}&scheduleId=${scheduleId}&tripId=${tripId}`);
  expect(within(screen.getByRole('list', { name: 'Ordered stops' })).getAllByRole('listitem')[0])
    .toHaveTextContent('Terminal');
  expect(fetchResponse).toHaveBeenCalledWith(routePath, expect.objectContaining({
    method: 'PUT',
    body: JSON.stringify({ stopIds: [secondStopId, firstStopId] }),
  }));
});
