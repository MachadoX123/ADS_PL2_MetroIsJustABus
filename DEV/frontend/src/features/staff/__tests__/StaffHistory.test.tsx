import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { StaffHistory } from '../../../pages/StaffHistory';
import { useAuthStore } from '../../auth/useAuthStore';
import * as staffApi from '../staffApi';

vi.mock('../staffApi', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../staffApi')>();
  return {
    ...actual,
    getStaffDisruptionHistory: vi.fn(),
    getStaffValidationHistory: vi.fn(),
  };
});

function renderStaffHistory() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <StaffHistory />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('StaffHistory (RF-056)', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().setAuth('staff-token', {
      id: 'a0e8400e-29b4-41d4-a716-446655440099',
      email: 'staff@metroisjustabus.pt',
      name: 'Staff Operator',
      role: 'staff',
      createdAt: '2026-11-28T18:00:00Z',
    });
    vi.clearAllMocks();
  });

  it('render_disruptionHistoryTab_displaysRevisionsAndFiltersByEventType', async () => {
    vi.mocked(staffApi.getStaffDisruptionHistory).mockResolvedValue([
      {
        id: '11111111-1111-4111-8111-111111111111',
        disruptionId: '22222222-2222-4222-8222-222222222222',
        version: 2,
        eventType: 'RESOLVED',
        type: 'DELAY',
        message: 'Traffic cleared on Blue Line',
        scopeType: 'LINE',
        lineId: '33333333-3333-4333-8333-333333333333',
        lineName: 'Blue Line',
        stopIds: null,
        plannedTripId: null,
        plannedTripLabel: null,
        startTime: null,
        endTime: null,
        status: 'RESOLVED',
        resolvedAt: '2026-12-08T11:00:00Z',
        changedBy: 'a0e8400e-29b4-41d4-a716-446655440099',
        changedAt: '2026-12-08T11:00:00Z',
      },
    ]);

    renderStaffHistory();

    await waitFor(() => {
      expect(screen.getByTestId('disruption-history-table')).toBeInTheDocument();
    });
    expect(screen.getByText('Traffic cleared on Blue Line')).toBeInTheDocument();
    expect(screen.getByText('v2')).toBeInTheDocument();
    expect(screen.getByText('Blue Line')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'View' })).toHaveAttribute(
      'href',
      '/staff/disruptions/22222222-2222-4222-8222-222222222222'
    );

    fireEvent.click(screen.getByTestId('disruption-event-filter-UPDATED'));
    await waitFor(() => {
      expect(staffApi.getStaffDisruptionHistory).toHaveBeenCalledWith('staff-token', {
        eventType: 'UPDATED',
        from: undefined,
        to: undefined,
        limit: 100,
      });
    });

    const tab = screen.getByTestId('history-tab-disruptions');
    expect(tab).toHaveAttribute('aria-controls', 'history-panel-disruptions');
    expect(screen.getByRole('tabpanel')).toHaveAttribute('aria-labelledby', 'history-tab-disruptions');

    fireEvent.change(screen.getByTestId('disruption-from-input'), {
      target: { value: '2026-12-08T08:00' },
    });
    fireEvent.change(screen.getByTestId('disruption-to-input'), {
      target: { value: '2026-12-08T12:00' },
    });

    await waitFor(() => {
      expect(staffApi.getStaffDisruptionHistory).toHaveBeenLastCalledWith('staff-token', {
        eventType: 'UPDATED',
        from: new Date('2026-12-08T08:00').toISOString(),
        to: new Date('2026-12-08T12:00').toISOString(),
        limit: 100,
      });
    });
  });

  it('switchTab_validationsTab_displaysPreservedTicketValidationHistoryAndFiltersByDateAndRange', async () => {
    vi.mocked(staffApi.getStaffDisruptionHistory).mockResolvedValue([]);
    vi.mocked(staffApi.getStaffValidationHistory).mockResolvedValue([
      {
        validationId: '55555555-5555-4555-8555-555555555555',
        ticketId: '66666666-6666-4666-8666-666666666666',
        ticketTypeCode: 'MONTHLY_PASS',
        ticketTypeName: 'Monthly Pass',
        occurrenceId: '77777777-7777-4777-8777-777777777777',
        plannedTripId: '88888888-8888-4888-8888-888888888888',
        serviceDate: '2026-12-08',
        operatorId: 'a0e8400e-29b4-41d4-a716-446655440099',
        validatedAt: '2026-12-08T08:45:00Z',
        outcome: 'ACCEPTED',
      },
    ]);

    renderStaffHistory();

    fireEvent.click(screen.getByTestId('history-tab-validations'));

    await waitFor(() => {
      expect(screen.getByTestId('validation-history-table')).toBeInTheDocument();
    });
    expect(screen.getByRole('tabpanel')).toHaveAttribute('aria-labelledby', 'history-tab-validations');
    expect(screen.getByText('Monthly Pass')).toBeInTheDocument();
    expect(screen.getByText('MONTHLY_PASS')).toBeInTheDocument();
    expect(screen.getByText('ACCEPTED')).toBeInTheDocument();
    expect(screen.getByText('2026-12-08')).toBeInTheDocument();

    fireEvent.change(screen.getByTestId('validation-service-date-input'), {
      target: { value: '2026-12-07' },
    });
    fireEvent.change(screen.getByTestId('validation-from-input'), {
      target: { value: '2026-12-07T07:00' },
    });
    fireEvent.change(screen.getByTestId('validation-to-input'), {
      target: { value: '2026-12-07T20:00' },
    });

    await waitFor(() => {
      expect(staffApi.getStaffValidationHistory).toHaveBeenLastCalledWith('staff-token', {
        serviceDate: '2026-12-07',
        from: new Date('2026-12-07T07:00').toISOString(),
        to: new Date('2026-12-07T20:00').toISOString(),
        limit: 100,
      });
    });
  });

  it('render_whenResultsReachLimit_displaysDiscreetTruncationNotice', async () => {
    const entries = Array.from({ length: 100 }, (_, i) => ({
      id: `11111111-1111-4111-8111-${String(i + 1).padStart(12, '0')}`,
      disruptionId: '22222222-2222-4222-8222-222222222222',
      version: i + 1,
      eventType: 'UPDATED' as const,
      type: 'DELAY' as const,
      message: `Update ${i + 1}`,
      scopeType: 'LINE' as const,
      lineId: '33333333-3333-4333-8333-333333333333',
      lineName: 'Blue Line',
      stopIds: null,
      plannedTripId: null,
      plannedTripLabel: null,
      startTime: null,
      endTime: null,
      status: 'ACTIVE' as const,
      resolvedAt: null,
      changedBy: 'a0e8400e-29b4-41d4-a716-446655440099',
      changedAt: '2026-12-08T11:00:00Z',
    }));
    vi.mocked(staffApi.getStaffDisruptionHistory).mockResolvedValue(entries);

    renderStaffHistory();

    await waitFor(() => {
      expect(screen.getByTestId('disruption-history-limit-notice')).toBeInTheDocument();
    });
    expect(screen.getByTestId('disruption-history-limit-notice')).toHaveTextContent(
      /Showing the most recent 100 entries/
    );
  });

  it('render_apiForbiddenError_showsErrorAlert', async () => {
    vi.mocked(staffApi.getStaffDisruptionHistory).mockRejectedValue(
      new staffApi.StaffApiError('FORBIDDEN', 'Insufficient permissions to access this resource', 403)
    );

    renderStaffHistory();

    await waitFor(() => {
      expect(screen.getByText('Insufficient permissions to access this resource')).toBeInTheDocument();
    });
  });
});
