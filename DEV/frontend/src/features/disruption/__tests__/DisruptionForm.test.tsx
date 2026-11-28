import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';

const mockLines = [
  { id: '660e8400-e29b-41d4-a716-446655440001', name: 'Blue Line', description: null, isActive: true, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
  { id: '770e8400-e29b-41d4-a716-446655440002', name: 'Red Line', description: null, isActive: true, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
];

const mockStops = [
  { id: '550e8400-e29b-41d4-a716-446655440001', name: 'Rossio', latitude: 38.71, longitude: -9.14, description: null, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
  { id: '550e8400-e29b-41d4-a716-446655440002', name: 'Baixa-Chiado', latitude: 38.71, longitude: -9.14, description: null, operationalState: 'NORMAL' as const, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
];

const mockMutateAsync = vi.fn().mockResolvedValue(undefined);

vi.mock('../useDisruptionsApi', () => ({
  useCreateDisruption: () => ({ mutateAsync: mockMutateAsync, isPending: false }),
}));

vi.mock('../../network/useLinesApi', () => ({
  useAllLines: () => ({ data: mockLines, isLoading: false }),
}));

vi.mock('../../network/useStopsApi', () => ({
  useAllStops: () => ({ data: mockStops, isLoading: false }),
}));

vi.mock('../../network/useSchedulesApi', () => ({
  useSchedulesByLineIdWithDetails: () => ({ data: [], isLoading: false }),
}));

import { DisruptionForm } from '../DisruptionForm';

function renderForm() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <DisruptionForm />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('DisruptionForm (TASK-DIS-14)', () => {
  beforeEach(() => {
    mockMutateAsync.mockClear();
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
    fireEvent.click(screen.getByTestId('submit-button'));

    expect(mockMutateAsync).toHaveBeenCalledWith(
      expect.objectContaining({
        type: 'DELAY',
        message: 'Test delay message',
        scopeType: 'LINE',
        lineId: mockLines[0].id,
      })
    );
  });
});
