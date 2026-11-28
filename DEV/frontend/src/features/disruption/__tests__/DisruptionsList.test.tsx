import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import type { Disruption } from '../../../types/disruption';

const mockActive: Disruption = {
  id: 'a0e8400e-29b4-41d4-a716-446655440001',
  type: 'DELAY',
  message: 'Line delayed due to traffic',
  scopeType: 'LINE',
  lineId: '660e8400-e29b-41d4-a716-446655440001',
  lineName: 'Blue Line',
  stopIds: null,
  stopNames: null,
  plannedTripId: null,
  plannedTripLabel: null,
  startTime: null,
  endTime: null,
  status: 'ACTIVE',
  resolvedAt: null,
  createdBy: 'a0e8400e-29b4-41d4-a716-446655440099',
  createdAt: '2026-11-28T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

const mockResolved: Disruption = {
  ...mockActive,
  id: 'a0e8400e-29b4-41d4-a716-446655440002',
  type: 'CANCELLATION',
  message: 'Stop closed for maintenance',
  scopeType: 'STOPS',
  stopNames: ['Rossio', 'Baixa-Chiado'],
  status: 'RESOLVED',
  resolvedAt: '2026-11-28T11:00:00Z',
};

const mockState = {
  data: [mockActive, mockResolved] as Disruption[] | undefined,
  isLoading: false,
  error: null as Error | null,
};

vi.mock('../useDisruptionsApi', () => ({
  useDisruptions: () => mockState,
  useResolveDisruption: () => ({ mutate: vi.fn(), isPending: false }),
}));

import { DisruptionsList } from '../DisruptionsList';

function renderList() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <DisruptionsList />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('DisruptionsList (TASK-DIS-14)', () => {
  beforeEach(() => {
    mockState.data = [mockActive, mockResolved];
    mockState.isLoading = false;
    mockState.error = null;
  });

  it('rendersHeaderAndNewButton', () => {
    renderList();
    expect(screen.getByRole('heading', { name: /Disruption Management/i })).toBeInTheDocument();
    expect(screen.getByTestId('new-disruption-button')).toBeInTheDocument();
  });

  it('rendersDisruptionRows_withTypeMessageAndStatus', () => {
    renderList();
    expect(screen.getByText('Line delayed due to traffic')).toBeInTheDocument();
    expect(screen.getByText('Stop closed for maintenance')).toBeInTheDocument();
    expect(screen.getByText('Blue Line')).toBeInTheDocument();
    expect(screen.getByText('Rossio, Baixa-Chiado')).toBeInTheDocument();
    expect(screen.getByText('ACTIVE')).toBeInTheDocument();
    expect(screen.getByText('RESOLVED')).toBeInTheDocument();
  });

  it('showsResolveButton_onlyForActiveDisruptions', () => {
    renderList();
    const resolveButtons = screen.getAllByTestId('resolve-button');
    expect(resolveButtons).toHaveLength(1);
  });

  it('showsEmptyMessage_whenNoDisruptions', () => {
    mockState.data = [];
    renderList();
    expect(screen.getByText('No disruptions found.')).toBeInTheDocument();
  });

  it('showsLoadingState_whenLoading', () => {
    mockState.data = undefined;
    mockState.isLoading = true;
    renderList();
    expect(screen.getByText('Loading disruptions...')).toBeInTheDocument();
  });
});
