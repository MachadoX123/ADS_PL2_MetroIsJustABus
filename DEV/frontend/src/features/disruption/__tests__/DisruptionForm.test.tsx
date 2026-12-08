import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { act, render, screen, fireEvent } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import type { Disruption } from '../../../types/disruption';
import { staffNetworkKeys } from '../../staff/network/useStaffNetwork';

const mockLines = [
  { id: '660e8400-e29b-41d4-a716-446655440001', name: 'Blue Line', description: null, isActive: true, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
  { id: '770e8400-e29b-41d4-a716-446655440002', name: 'Red Line', description: null, isActive: true, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
];

const mockStops = [
  { id: '550e8400-e29b-41d4-a716-446655440001', name: 'Rossio', latitude: 38.71, longitude: -9.14, description: null, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
  { id: '550e8400-e29b-41d4-a716-446655440002', name: 'Baixa-Chiado', latitude: 38.71, longitude: -9.14, description: null, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
];

const mockMutateAsync = vi.fn().mockResolvedValue(undefined);
const mockUpdate = vi.fn().mockResolvedValue(undefined);
const replacementTrip = 'ebd725a4-7548-49e2-b935-6b935eea6a55';
const retiredStop = { id: '550e8400-e29b-41d4-a716-446655440003', name: 'Retired stop', isActive: false };
const original: Disruption = {
  id: '660e8400-e29b-41d4-a716-446655440002',
  type: 'DELAY',
  scopeType: 'LINE',
  status: 'ACTIVE',
  message: 'Original delay',
  lineId: mockLines[0].id,
  lineName: mockLines[0].name,
  plannedTripId: null,
  plannedTripLabel: null,
  stopIds: null,
  stopNames: null,
  startTime: null,
  endTime: null,
  resolvedAt: null,
  createdBy: '660e8400-e29b-41d4-a716-446655440003',
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

vi.mock('../useDisruptionsApi', () => ({
  useCreateDisruption: () => ({ mutateAsync: mockMutateAsync, isPending: false }),
  useUpdateDisruption: () => ({ mutateAsync: mockUpdate, isPending: false }),
}));

vi.mock('../../network/useLinesApi', () => ({
  useAllLines: () => ({ data: mockLines, isLoading: false }),
}));

vi.mock('../../network/useStopsApi', () => ({
  useAllStops: () => ({ data: mockStops, isLoading: false }),
}));

vi.mock('../../network/useSchedulesApi', () => ({
  useSchedulesByLineIdWithDetails: (lineId?: string) => ({
    data: lineId ? [{ name: 'Weekday', plannedTrips: [{ id: replacementTrip, tripNumber: '22', direction: 'OUTBOUND' }] }] : [],
    isLoading: false,
  }),
}));

import { DisruptionForm } from '../DisruptionForm';

function renderForm(disruption?: Disruption) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  queryClient.setQueryData(staffNetworkKeys.stops, [retiredStop]);
  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <DisruptionForm disruption={disruption} />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('DisruptionForm (TASK-DIS-14)', () => {
  beforeEach(() => {
    mockMutateAsync.mockClear();
    mockUpdate.mockClear();
  });

  it('rendersAllFormFields', () => {
    renderForm();
    expect(screen.getByTestId('type-select')).toBeInTheDocument();
    expect(screen.getByTestId('message-input')).toBeInTheDocument();
    expect(screen.getByTestId('scope-select')).toBeInTheDocument();
    expect(screen.getByTestId('submit-button')).toBeInTheDocument();
  });

  it('showsLineSelector_whenScopeIsLine', () => {
    renderForm();
    fireEvent.change(screen.getByTestId('scope-select'), { target: { value: 'LINE' } });
    expect(screen.getByTestId('line-select')).toBeInTheDocument();
  });

  it('showsStopsPicker_whenScopeIsStops', () => {
    renderForm();
    fireEvent.change(screen.getByTestId('scope-select'), { target: { value: 'STOPS' } });
    expect(screen.getByTestId('stops-picker')).toBeInTheDocument();
    expect(screen.getByText('Rossio')).toBeInTheDocument();
    expect(screen.getByText('Baixa-Chiado')).toBeInTheDocument();
  });

  it('showsTripSelectors_whenScopeIsTrips', () => {
    renderForm();
    fireEvent.change(screen.getByTestId('scope-select'), { target: { value: 'TRIPS' } });
    expect(screen.getByTestId('trip-line-select')).toBeInTheDocument();
  });

  it('submitsWithCorrectPayload_forLineScope', async () => {
    renderForm();
    fireEvent.change(screen.getByTestId('type-select'), { target: { value: 'DELAY' } });
    fireEvent.change(screen.getByTestId('message-input'), { target: { value: 'Test delay message' } });
    fireEvent.change(screen.getByTestId('scope-select'), { target: { value: 'LINE' } });
    fireEvent.change(screen.getByTestId('line-select'), { target: { value: mockLines[0].id } });
    await act(async () => { fireEvent.click(screen.getByTestId('submit-button')); });

    expect(mockMutateAsync).toHaveBeenCalledWith(
      expect.objectContaining({
        type: 'DELAY',
        message: 'Test delay message',
        scopeType: 'LINE',
        lineId: mockLines[0].id,
      })
    );
  });

  it('submit_lineRetarget_sendsTheNewLineWithScopeAndTypeFixed', async () => {
    renderForm(original);
    expect(screen.getByTestId('scope-select')).toBeDisabled();
    expect(screen.getByTestId('type-select')).toBeDisabled();
    fireEvent.change(screen.getByTestId('line-select'), { target: { value: mockLines[1].id } });
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Save changes' })); });
    expect(mockUpdate).toHaveBeenCalledWith({ id: original.id, dto: { lineId: mockLines[1].id } });
  });

  it('submit_historicalLineAndUnchangedTime_sendsOnlyTheMessage', async () => {
    const retiredLine = '770e8400-e29b-41d4-a716-446655440003';
    renderForm({ ...original, lineId: retiredLine, lineName: 'Retired line', startTime: '2030-06-01T10:00:53Z' });
    expect(screen.getByTestId('line-select')).toHaveValue(retiredLine);
    fireEvent.change(screen.getByTestId('message-input'), { target: { value: 'New message' } });
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Save changes' })); });
    expect(mockUpdate).toHaveBeenCalledWith({ id: original.id, dto: { message: 'New message' } });
  });

  it('submit_stopRetarget_rejectsEmptySelectionAndRetainsHistoricalStop', async () => {
    renderForm({ ...original, scopeType: 'STOPS', lineId: null, stopIds: [retiredStop.id] });
    const existing = screen.getByRole('checkbox', { name: retiredStop.name });
    const save = screen.getByRole('button', { name: 'Save changes' });
    expect(existing).toBeChecked();
    fireEvent.click(existing);
    fireEvent.click(save);
    expect(screen.getByRole('alert')).toHaveTextContent('Select at least one stop.');
    expect(mockUpdate).not.toHaveBeenCalled();

    fireEvent.click(existing);
    fireEvent.click(screen.getByRole('checkbox', { name: mockStops[1].name }));
    await act(async () => { fireEvent.click(save); });
    expect(mockUpdate).toHaveBeenCalledWith({ id: original.id, dto: { stopIds: [retiredStop.id, mockStops[1].id] } });
  });

  it('submit_tripRetarget_sendsOnlyTheReplacementTripIdentifier', async () => {
    renderForm({
      ...original, scopeType: 'TRIPS', lineId: null, plannedTripId: 'ebd725a4-7548-49e2-b935-6b935eea6a56',
      plannedTripLabel: 'Trip 21 (inactive)',
    });
    expect(screen.getByText('Current trip: Trip 21 (inactive)')).toBeVisible();
    expect(screen.queryByTestId('trip-select')).not.toBeInTheDocument();
    fireEvent.change(screen.getByTestId('trip-line-select'), { target: { value: mockLines[1].id } });
    fireEvent.change(screen.getByTestId('trip-select'), { target: { value: replacementTrip } });
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Save changes' })); });
    expect(mockUpdate).toHaveBeenCalledWith({ id: original.id, dto: { plannedTripId: replacementTrip } });
  });

  it('submit_periodEdit_checksOrderAndSerializesTheChangedTime', async () => {
    renderForm({
      ...original, scopeType: 'PERIOD', lineId: null,
      startTime: '2030-06-01T10:00:00Z', endTime: '2030-06-01T12:00:00Z',
    });
    const start = screen.getByTestId('start-time-input') as HTMLInputElement;
    const end = screen.getByTestId('end-time-input');
    const save = screen.getByRole('button', { name: 'Save changes' });
    fireEvent.change(end, { target: { value: start.value } });
    fireEvent.click(save);
    expect(screen.getByRole('alert')).toHaveTextContent('End time must be after start time.');
    expect(mockUpdate).not.toHaveBeenCalled();

    const later = '2030-06-03T11:30';
    fireEvent.change(end, { target: { value: later } });
    await act(async () => { fireEvent.click(save); });
    expect(mockUpdate).toHaveBeenCalledWith({ id: original.id, dto: { endTime: new Date(later).toISOString() } });
  });

  it('submit_failedUpdate_keepsTheDraftForRetry', async () => {
    mockUpdate.mockRejectedValueOnce(new Error('Could not save the edit.'));
    renderForm(original);
    const message = screen.getByTestId('message-input');
    const save = screen.getByRole('button', { name: 'Save changes' });
    fireEvent.change(message, { target: { value: 'Draft revision' } });
    fireEvent.click(save);
    expect(await screen.findByRole('alert')).toHaveTextContent('Could not save the edit.');
    expect(message).toHaveValue('Draft revision');
    await act(async () => { fireEvent.click(save); });
    expect(mockUpdate).toHaveBeenCalledTimes(2);
  });
});
