import React from 'react';
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest';
import { renderHook, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { registerUser, AuthApiError } from '../authApi';
import { useRegisterMutation } from '../useRegisterMutation';
import { useAuthStore } from '../useAuthStore';
import type { RegisterRequest, RegisterResponse } from '../../../types/auth';

describe('account-creation (TASK-ACC-08): useRegisterMutation and authApi', () => {
  const mockPayload: RegisterRequest = {
    email: 'carlos.mendes@example.com',
    password: 'Password123',
    name: 'Carlos Mendes',
  };

  const mockResponse: RegisterResponse = {
    user: {
      id: 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11',
      email: 'carlos.mendes@example.com',
      name: 'Carlos Mendes',
      role: 'passenger',
      createdAt: '2026-10-27T16:20:00Z',
    },
    token: 'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.valid-jwt-token',
  };

  beforeEach(() => {
    localStorage.clear();
    useAuthStore.getState().logout();
    vi.restoreAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('registerUser_validPassengerPayload_returnsCreatedUserAndToken', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => mockResponse,
    } as unknown as Response);

    const result = await registerUser(mockPayload);

    expect(globalThis.fetch).toHaveBeenCalledTimes(1);
    expect(globalThis.fetch).toHaveBeenCalledWith('/api/v1/auth/register', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
      },
      body: JSON.stringify(mockPayload),
    });
    expect(result).toEqual(mockResponse);
  });

  it('registerUser_conflict409ErrorEnvelope_throwsAuthApiErrorWithSpecificCode', async () => {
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

    await expect(registerUser(mockPayload)).rejects.toThrow(AuthApiError);
    await expect(registerUser(mockPayload)).rejects.toMatchObject({
      code: 'EMAIL_ALREADY_EXISTS',
      message: 'Unable to register with this email. If you already have an account, please try signing in.',
      status: 409,
    });
  });

  it('registerUser_validationError400Envelope_throwsAuthApiErrorWithValidationDetails', async () => {
    const errorBody = {
      error: {
        code: 'VALIDATION_ERROR',
        message: 'Password must be between 8 and 128 characters long',
      },
    };

    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: false,
      status: 400,
      json: async () => errorBody,
    } as unknown as Response);

    await expect(registerUser(mockPayload)).rejects.toThrow(AuthApiError);
    await expect(registerUser(mockPayload)).rejects.toMatchObject({
      code: 'VALIDATION_ERROR',
      message: 'Password must be between 8 and 128 characters long',
      status: 400,
    });
  });

  it('useRegisterMutation_successfulRegistration_transitionsStoreToAuthenticatedAndInvokesNavigation', async () => {
    globalThis.fetch = vi.fn().mockResolvedValue({
      ok: true,
      status: 201,
      json: async () => mockResponse,
    } as unknown as Response);

    const queryClient = new QueryClient({
      defaultOptions: {
        mutations: { retry: false },
        queries: { retry: false },
      },
    });

    const wrapper = ({ children }: { children: React.ReactNode }) => (
      <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
    );

    const mockNavigate = vi.fn();

    expect(useAuthStore.getState().isAuthenticated).toBe(false);
    expect(useAuthStore.getState().token).toBeNull();
    expect(useAuthStore.getState().user).toBeNull();

    const { result } = renderHook(
      () => useRegisterMutation({ onSuccessNavigate: mockNavigate }),
      { wrapper },
    );

    result.current.mutate(mockPayload);

    await waitFor(() => expect(result.current.isSuccess).toBe(true));

    expect(useAuthStore.getState().isAuthenticated).toBe(true);
    expect(useAuthStore.getState().token).toBe(mockResponse.token);
    expect(useAuthStore.getState().user).toEqual(mockResponse.user);
    expect(mockNavigate).toHaveBeenCalledTimes(1);
  });
});
