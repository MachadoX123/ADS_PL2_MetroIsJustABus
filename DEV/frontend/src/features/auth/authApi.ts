import type { LoginRequest, LoginResponse, RegisterRequest, RegisterResponse } from '../../types/auth';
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
