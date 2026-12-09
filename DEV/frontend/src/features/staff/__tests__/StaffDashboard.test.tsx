import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { StaffDashboard } from '../../../pages/StaffDashboard';
import { useAuthStore } from '../../auth/useAuthStore';
import * as staffApi from '../staffApi';

vi.mock('../staffApi', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../staffApi')>();
  return {
    ...actual,
    getStaffOverview: vi.fn(),
  };
});

describe('StaffDashboard (RF-017, TASK-RBAC-05)', () => {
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

  it('render_staffOverviewResolved_displaysOperationalSections', async () => {
    vi.mocked(staffApi.getStaffOverview).mockResolvedValue({
      operatorId: 'a0e8400e-29b4-41d4-a716-446655440099',
      name: 'Staff Operator',
      email: 'staff@metroisjustabus.pt',
      role: 'staff',
      sections: [
        'network-and-schedules',
        'disruptions',
        'trip-capacity',
        'ticket-catalogue',
        'validation-activity',
        'activity-history',
      ],
    });

    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false } },
    });

    render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter>
          <StaffDashboard />
        </MemoryRouter>
      </QueryClientProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId('staff-section-network-and-schedules')).toBeInTheDocument();
    });
    const disruptionsCard = screen.getByTestId('staff-section-disruptions');
    expect(disruptionsCard).toBeInTheDocument();
    expect(disruptionsCard.closest('a')).toHaveAttribute('href', '/staff/disruptions');
    expect(screen.getByRole('link', { name: /Network & Schedules/ })).toHaveAttribute('href', '/staff/network');
    expect(screen.getByRole('link', { name: /Trip Capacity & Occupancy/ })).toHaveAttribute('href', '/lines');
    expect(screen.getByRole('link', { name: /Ticket Catalogue/ })).toHaveAttribute('href', '/staff/ticket-catalogue');
    expect(screen.getByRole('link', { name: /Validation Activity/ })).toHaveAttribute('href', '/staff/reports');
    const historyCard = screen.getByTestId('staff-section-activity-history');
    expect(historyCard).toBeInTheDocument();
    expect(historyCard.closest('a')).toHaveAttribute('href', '/staff/history');
  });
});
