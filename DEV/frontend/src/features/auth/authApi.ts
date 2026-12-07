import type { LoginRequest, LoginResponse, RegisterRequest, RegisterResponse, UserSummary } from '../../types/auth';
import { LoginResponseSchema, RegisterResponseSchema, ApiErrorResponseSchema } from '../../types/auth';

export class AuthApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'AuthApiError';
    this.code = code;
    this.status = status;
  }
}

export async function registerUser(payload: RegisterRequest): Promise<RegisterResponse> {
  const response = await fetch('/api/v1/auth/register', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
    body: JSON.stringify(payload),
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new AuthApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new AuthApiError(
      'UNKNOWN_ERROR',
      response.statusText || 'An unexpected error occurred during registration',
      response.status
    );
  }

  const parsedSuccess = RegisterResponseSchema.safeParse(data);
  if (!parsedSuccess.success) {
    throw new AuthApiError(
      'INVALID_RESPONSE_FORMAT',
      'The server response did not match the expected user registration schema',
      response.status
    );
  }

  return parsedSuccess.data;
}

export async function loginUser(payload: LoginRequest): Promise<LoginResponse> {
  const response = await fetch('/api/v1/auth/login', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
    body: JSON.stringify(payload),
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new AuthApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new AuthApiError(
      'UNKNOWN_ERROR',
      response.statusText || 'An unexpected error occurred during login',
      response.status
    );
  }

  const parsedSuccess = LoginResponseSchema.safeParse(data);
  if (!parsedSuccess.success) {
    throw new AuthApiError(
      'INVALID_RESPONSE_FORMAT',
      'The server response did not match the expected login schema',
      response.status
    );
  }

  return parsedSuccess.data;
}

export async function logoutUser(token?: string | null): Promise<void> {
  if (!token) return;

  try {
    await fetch('/api/v1/auth/logout', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json',
        Authorization: `Bearer ${token}`,
      },
    });
  } catch {
    // Network failures during logout should not prevent local session clearance
  }
}

export async function validateSession(token: string, signal?: AbortSignal): Promise<UserSummary> {
  const response = await fetch('/api/v1/auth/me', {
    method: 'GET',
    headers: {
      Accept: 'application/json',
      Authorization: `Bearer ${token}`,
    },
    signal,
  });

  if (!response.ok) {
    throw new AuthApiError('INVALID_TOKEN', 'Session token is invalid or has been revoked', response.status);
  }

  const data = await response.json();
  return data as UserSummary;
}
