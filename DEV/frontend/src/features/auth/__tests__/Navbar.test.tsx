import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Navbar } from '../../../components/Navbar';
import { useAuthStore } from '../useAuthStore';
import * as authApi from '../authApi';

vi.mock('../authApi', () => ({
  logoutUser: vi.fn().mockResolvedValue(undefined),
}));

function renderNavbar(queryClient: QueryClient) {
  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Navbar />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('login-logout (TASK-AUTH-07, TASK-AUTH-15): Navbar session state, role presentation and Logout', () => {
  let queryClient: QueryClient;

  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    queryClient = new QueryClient();
    vi.spyOn(queryClient, 'clear');
    vi.clearAllMocks();
  });

  it('render_unauthenticated_showsSignInAndRegisterLinks', () => {
    renderNavbar(queryClient);

    expect(screen.getByTestId('nav-login-link')).toBeInTheDocument();
    expect(screen.getByTestId('nav-register-link')).toBeInTheDocument();
    expect(screen.queryByTestId('logout-button')).not.toBeInTheDocument();
    expect(screen.queryByTestId('nav-staff-link')).not.toBeInTheDocument();
  });

  it('render_authenticatedStaff_showsUserGreetingAndStaffRoleBadge', () => {
    useAuthStore.getState().setAuth('mock-token', {
      id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
      email: 'staff@metroisjustabus.pt',
      name: 'Manuel Staff',
      role: 'staff',
      createdAt: '2026-11-17T17:00:00Z',
    });

    renderNavbar(queryClient);

    expect(screen.getByTestId('user-greeting')).toHaveTextContent('Manuel Staff');
    expect(screen.getByTestId('user-role-badge')).toHaveTextContent('staff');
    expect(screen.getByTestId('nav-dashboard-link')).toBeInTheDocument();
    expect(screen.queryByTestId('nav-staff-link')).not.toBeInTheDocument();
    expect(screen.queryByTestId('staff-disruptions-link')).not.toBeInTheDocument();
    expect(screen.getByTestId('logout-button')).toBeInTheDocument();
    expect(screen.queryByTestId('nav-login-link')).not.toBeInTheDocument();
  });

  it('render_authenticatedPassenger_hidesRoleBadge', () => {
    useAuthStore.getState().setAuth('mock-token', {
      id: 'c049882e-1234-467a-9a0b-b7a1cd1d1010',
      email: 'passenger@example.com',
      name: 'Ana Passenger',
      role: 'passenger',
      createdAt: '2026-11-17T17:00:00Z',
    });

    renderNavbar(queryClient);

    expect(screen.getByTestId('user-greeting')).toHaveTextContent('Ana Passenger');
    // Passenger role badge and Staff Area link must NOT be displayed (RF-017, RNF-012, TASK-AUTH-15)
    expect(screen.queryByTestId('user-role-badge')).not.toBeInTheDocument();
    expect(screen.queryByTestId('nav-staff-link')).not.toBeInTheDocument();
    expect(screen.getByTestId('logout-button')).toBeInTheDocument();
  });

  it('click_logoutButton_dispatchesLogoutApiClearsStoreAndPurgesQueryCache', async () => {
    useAuthStore.getState().setAuth('mock-token-abc', {
      id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
      email: 'staff@metroisjustabus.pt',
      name: 'Manuel Staff',
      role: 'staff',
      createdAt: '2026-11-17T17:00:00Z',
    });

    renderNavbar(queryClient);

    const logoutBtn = screen.getByTestId('logout-button');
    fireEvent.click(logoutBtn);

    await waitFor(() => {
      expect(authApi.logoutUser).toHaveBeenCalledWith('mock-token-abc');
      expect(useAuthStore.getState().isAuthenticated).toBe(false);
      expect(useAuthStore.getState().token).toBeNull();
      expect(useAuthStore.getState().user).toBeNull();
      expect(queryClient.clear).toHaveBeenCalled();
    });
  });
});
