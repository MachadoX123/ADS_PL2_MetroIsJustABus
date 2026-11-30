import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';

vi.mock('../../auth/jwtUtils', () => ({
  isTokenExpired: () => false,
  decodeTokenToUser: () => null,
}));

import { ProtectedRoute } from '../../../components/ProtectedRoute';
import { useAuthStore } from '../../auth/useAuthStore';

function renderWithRoutes() {
  return render(
    <MemoryRouter initialEntries={['/staff/disruptions']}>
      <Routes>
        <Route path="/" element={<div data-testid="home-page">Home</div>} />
        <Route element={<ProtectedRoute />}>
          <Route path="/staff/disruptions" element={<div data-testid="staff-page">Staff Disruptions</div>} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe('ProtectedRoute (RF-051)', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  it('unauthenticated_redirectsToHome', () => {
    renderWithRoutes();
    expect(screen.queryByTestId('staff-page')).not.toBeInTheDocument();
    expect(screen.getByTestId('home-page')).toBeInTheDocument();
  });

  it('passengerRole_redirectsToHome', () => {
    useAuthStore.setState({
      token: 'mock-token',
      isAuthenticated: true,
      user: {
        id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
        email: 'passenger@example.com',
        name: 'Maria Santos',
        role: 'passenger',
        createdAt: '2026-11-17T17:00:00Z',
      },
    });
    renderWithRoutes();
    expect(screen.queryByTestId('staff-page')).not.toBeInTheDocument();
    expect(screen.getByTestId('home-page')).toBeInTheDocument();
  });

  it('staffRole_rendersProtectedContent', () => {
    useAuthStore.setState({
      token: 'mock-token',
      isAuthenticated: true,
      user: {
        id: 'a0e8400e-29b4-41d4-a716-446655440099',
        email: 'staff@metroisjustabus.pt',
        name: 'Staff Operator',
        role: 'staff',
        createdAt: '2026-11-28T00:00:00Z',
      },
    });
    renderWithRoutes();
    expect(screen.getByTestId('staff-page')).toBeInTheDocument();
  });
});
