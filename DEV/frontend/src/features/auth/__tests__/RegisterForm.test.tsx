import React from 'react';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { RegisterForm } from '../RegisterForm';
import { useAuthStore } from '../useAuthStore';

function renderWithClient(ui: React.ReactElement) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return render(
    <QueryClientProvider client={queryClient}>{ui}</QueryClientProvider>
  );
}

describe('account-creation (TASK-ACC-09): RegisterForm', () => {
  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('render_initialForm_displaysAllFormFieldsAndSubmitButton', () => {
    renderWithClient(<RegisterForm />);

    expect(screen.getByLabelText(/Full Name/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/Email address/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/^Password/i)).toBeInTheDocument();
    expect(screen.getByTestId('register-submit-button')).toBeInTheDocument();
  });

  it('submit_emptyRequiredFields_displaysClientValidationErrors', async () => {
    renderWithClient(<RegisterForm />);

    const submitBtn = screen.getByTestId('register-submit-button');
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText('Email is required')).toBeInTheDocument();
      expect(screen.getByText('Password is required')).toBeInTheDocument();
    });
  });

  it('submit_passwordShorterThan8Chars_displaysInlineValidationError', async () => {
    renderWithClient(<RegisterForm />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'carlos.mendes@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'short' },
    });

    fireEvent.click(screen.getByTestId('register-submit-button'));

    await waitFor(() => {
      expect(
        screen.getByText('Password must be at least 8 characters long')
      ).toBeInTheDocument();
    });
  });

  it('submit_invalidEmailFormat_displaysInlineValidationError', async () => {
    renderWithClient(<RegisterForm />);

    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'not-an-email' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'Password123' },
    });

    fireEvent.click(screen.getByTestId('register-submit-button'));

    await waitFor(() => {
      expect(
        screen.getByText('Invalid email address format')
      ).toBeInTheDocument();
    });
  });

  it('submit_duplicateEmailApiError409_displaysConflictAlertBanner', async () => {
    const errorBody = {
      error: {
        code: 'EMAIL_ALREADY_EXISTS',
        message: 'Unable to register with this email. If you already have an account, please try signing in.',
      },
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 409,
      json: async () => errorBody,
    } as unknown as Response);

    renderWithClient(<RegisterForm />);

    fireEvent.change(screen.getByLabelText(/Full Name/i), {
      target: { value: 'Carlos Mendes' },
    });
    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'carlos.mendes@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'Password123' },
    });

    fireEvent.click(screen.getByTestId('register-submit-button'));

    await waitFor(() => {
      expect(screen.getByTestId('api-error-alert')).toBeInTheDocument();
      expect(
        screen.getByText('Unable to register with this email. If you already have an account, please try signing in.')
      ).toBeInTheDocument();
    });
  });

  it('submit_successfulRegistration_triggersNavigationCallback', async () => {
    const mockSuccessResponse = {
      user: {
        id: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
        email: 'carlos.mendes@example.com',
        name: 'Carlos Mendes',
        role: 'passenger',
        createdAt: '2026-10-27T16:20:00Z',
      },
      token: 'jwt-token-xyz',
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => mockSuccessResponse,
    } as unknown as Response);

    const mockNavigate = vi.fn();
    renderWithClient(<RegisterForm onSuccessNavigate={mockNavigate} />);

    fireEvent.change(screen.getByLabelText(/Full Name/i), {
      target: { value: 'Carlos Mendes' },
    });
    fireEvent.change(screen.getByLabelText(/Email address/i), {
      target: { value: 'carlos.mendes@example.com' },
    });
    fireEvent.change(screen.getByLabelText(/^Password/i), {
      target: { value: 'Password123' },
    });

    fireEvent.click(screen.getByTestId('register-submit-button'));

    await waitFor(() => {
      expect(mockNavigate).toHaveBeenCalledTimes(1);
    });

    expect(useAuthStore.getState().isAuthenticated).toBe(true);
    expect(useAuthStore.getState().token).toBe('jwt-token-xyz');
    expect(useAuthStore.getState().user?.email).toBe('carlos.mendes@example.com');
  });
});
