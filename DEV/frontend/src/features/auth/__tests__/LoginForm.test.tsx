import React from 'react';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { LoginForm } from '../LoginForm';
import { useAuthStore } from '../useAuthStore';

function renderWithClient(ui: React.ReactElement, client?: QueryClient) {
  const queryClient =
    client ||
    new QueryClient({
      defaultOptions: {
        queries: { retry: false },
        mutations: { retry: false },
      },
    });
  return render(
    <QueryClientProvider client={queryClient}>{ui}</QueryClientProvider>
  );
}

describe('login-logout (TASK-AUTH-08): LoginForm and Session Termination', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('render_initialForm_displaysAllFormFieldsAndSubmitButton', () => {
    renderWithClient(<LoginForm />);

    const emailInput = screen.getByLabelText(/Email address/i);
    const passwordInput = screen.getByLabelText(/^Password/i);

    expect(emailInput).toBeInTheDocument();
    expect(emailInput).toBeRequired();
    expect(emailInput).toHaveAttribute('aria-required', 'true');

    expect(passwordInput).toBeInTheDocument();
    expect(passwordInput).toBeRequired();
    expect(passwordInput).toHaveAttribute('aria-required', 'true');

    expect(screen.getByTestId('login-submit-button')).toBeInTheDocument();
  });

  it('submit_emptyRequiredFields_displaysClientValidationErrors', async () => {
    renderWithClient(<LoginForm />);

    const submitBtn = screen.getByTestId('login-submit-button');
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText('Email is required')).toBeInTheDocument();
      expect(screen.getByText('Password is required')).toBeInTheDocument();
    });
  });

  it('submit_invalidEmailFormat_displaysClientValidationError', async () => {
    renderWithClient(<LoginForm />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'invalid-email-address' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'Password123!' },
    });

    fireEvent.click(screen.getByTestId('login-submit-button'));

    await waitFor(() => {
      expect(screen.getByText('Invalid email address format')).toBeInTheDocument();
    });
  });

  it('submit_passwordExceeding128Chars_displaysClientValidationError', async () => {
    renderWithClient(<LoginForm />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'passenger@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'a'.repeat(129) },
    });

    fireEvent.click(screen.getByTestId('login-submit-button'));

    await waitFor(() => {
      expect(
        screen.getByText('Password must not exceed 128 characters')
      ).toBeInTheDocument();
    });
  });

  it('submit_validCredentials_callsLoginApiAndUpdatesAuthStore', async () => {
    const mockResponse = {
      token: 'jwt-token-login-test-123',
      user: {
        id: 'f049882e-1234-467a-9a0b-b7a1cd1d1010',
        email: 'passenger@example.com',
        name: 'Maria Santos',
        role: 'passenger',
        createdAt: '2026-11-17T17:00:00Z',
      },
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 200,
      json: async () => mockResponse,
    } as unknown as Response);

    const onSuccessNavigate = vi.fn();
    renderWithClient(<LoginForm onSuccessNavigate={onSuccessNavigate} />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'passenger@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'Password123!' },
    });

    fireEvent.click(screen.getByTestId('login-submit-button'));

    await waitFor(() => {
      expect(globalThis.fetch).toHaveBeenCalledWith(
        '/api/v1/auth/login',
        expect.objectContaining({
          method: 'POST',
          body: JSON.stringify({
            email: 'passenger@example.com',
            password: 'Password123!',
          }),
        })
      );
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().token).toBe('jwt-token-login-test-123');
      expect(useAuthStore.getState().user?.email).toBe('passenger@example.com');
      expect(onSuccessNavigate).toHaveBeenCalled();
    });
  });

  it('submit_invalidCredentials_displays401ErrorMessage', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 401,
      statusText: 'Unauthorized',
      json: async () => ({
        error: {
          code: 'INVALID_CREDENTIALS',
          message: 'Invalid email or password',
        },
      }),
    } as unknown as Response);

    renderWithClient(<LoginForm />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'passenger@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'WrongPassword' },
    });

    fireEvent.click(screen.getByTestId('login-submit-button'));

    await waitFor(() => {
      expect(screen.getByTestId('api-error-alert')).toBeInTheDocument();
      expect(screen.getByText('Invalid email or password')).toBeInTheDocument();
    });

    expect(useAuthStore.getState().isAuthenticated).toBe(false);
  });
});
