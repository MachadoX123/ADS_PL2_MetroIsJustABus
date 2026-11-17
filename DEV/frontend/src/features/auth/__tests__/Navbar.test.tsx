import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Navbar } from '../../../components/Navbar';
import { useAuthStore } from '../useAuthStore';

function renderNavbar(queryClient: QueryClient) {
  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Navbar />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('login-logout (TASK-AUTH-07, TASK-AUTH-08): Navbar session state and Logout', () => {
  let queryClient: QueryClient;

  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    queryClient = new QueryClient();
    vi.spyOn(queryClient, 'clear');
  });

  it('render_unauthenticated_showsSignInAndRegisterLinks', () => {
    renderNavbar(queryClient);

    expect(screen.getByTestId('nav-login-link')).toBeInTheDocument();
    expect(screen.getByTestId('nav-register-link')).toBeInTheDocument();
    expect(screen.queryByTestId('logout-button')).not.toBeInTheDocument();
  });

  it('render_authenticated_showsUserGreetingRoleAndSignOutButton', () => {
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
    expect(screen.getByTestId('logout-button')).toBeInTheDocument();
    expect(screen.queryByTestId('nav-login-link')).not.toBeInTheDocument();
  });

  it('click_logoutButton_clearsAuthStoreAndPurgesQueryCache', () => {
    useAuthStore.getState().setAuth('mock-token', {
      id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
      email: 'staff@metroisjustabus.pt',
      name: 'Manuel Staff',
      role: 'staff',
      createdAt: '2026-11-17T17:00:00Z',
    });

    renderNavbar(queryClient);

    const logoutBtn = screen.getByTestId('logout-button');
    fireEvent.click(logoutBtn);

    expect(useAuthStore.getState().isAuthenticated).toBe(false);
    expect(useAuthStore.getState().token).toBeNull();
    expect(useAuthStore.getState().user).toBeNull();
    expect(queryClient.clear).toHaveBeenCalled();
  });
});
