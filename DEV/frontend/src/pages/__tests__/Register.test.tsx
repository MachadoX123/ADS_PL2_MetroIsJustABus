import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { BrowserRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Register } from '../Register';
import { useAuthStore } from '../../features/auth/useAuthStore';

function renderRegisterPage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Register />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

describe('account-creation (TASK-ACC-09): Register Page', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  it('render_unauthenticatedUser_displaysRegistrationHeaderAndForm', () => {
    renderRegisterPage();

    expect(
      screen.getByRole('heading', { name: /MetroIsJustABus/i })
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Create an account to purchase tickets/i)
    ).toBeInTheDocument();
    expect(screen.getByTestId('register-submit-button')).toBeInTheDocument();
  });

  it('render_authenticatedUser_displaysAlreadySignedInAlert', () => {
    useAuthStore.getState().setAuth('mock-token', {
      id: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
      email: 'carlos.mendes@example.com',
      name: 'Carlos Mendes',
      role: 'passenger',
      createdAt: '2026-10-27T16:20:00Z',
    });

    renderRegisterPage();

    expect(
      screen.getByText(/You are already signed in as/i)
    ).toBeInTheDocument();
    expect(screen.getByText('carlos.mendes@example.com')).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: /Go to Dashboard/i })
    ).toBeInTheDocument();
  });
});
