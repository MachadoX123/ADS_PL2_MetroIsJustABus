import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Login } from '../Login';
import { useAuthStore } from '../../features/auth/useAuthStore';

function renderLoginPage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Login />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('login-logout (TASK-AUTH-06, TASK-AUTH-08): Login Page', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  it('render_unauthenticatedUser_displaysLoginHeaderAndForm', () => {
    renderLoginPage();

    expect(
      screen.getByRole('heading', { name: /MetroIsJustABus/i })
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Sign in to access your transit tickets/i)
    ).toBeInTheDocument();
    expect(screen.getByTestId('login-submit-button')).toBeInTheDocument();
  });

  it('render_authenticatedUser_displaysAlreadySignedInAlert', () => {
    useAuthStore.getState().setAuth('mock-token', {
      id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
      email: 'passenger@example.com',
      name: 'Maria Santos',
      role: 'passenger',
      createdAt: '2026-11-17T17:00:00Z',
    });

    renderLoginPage();

    expect(screen.getByText(/You are already signed in as/i)).toBeInTheDocument();
    expect(screen.getByText(/passenger@example.com/i)).toBeInTheDocument();
    expect(screen.queryByTestId('login-submit-button')).not.toBeInTheDocument();
  });
});
