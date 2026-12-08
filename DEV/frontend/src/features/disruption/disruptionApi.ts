import type {
  Disruption,
  DisruptionHistoryEntry,
  DisruptionStatus,
  CreateDisruptionRequest,
  UpdateDisruptionRequest,
} from '../../types/disruption';
import { DisruptionHistoryEntrySchema, DisruptionSchema } from '../../types/disruption';
import { ApiErrorResponseSchema } from '../../types/network';
import { z } from 'zod';

export class DisruptionApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'DisruptionApiError';
    this.code = code;
    this.status = status;
  }
}

function getAuthToken(): string | null {
  try {
    const stored = localStorage.getItem('auth-storage');
    if (stored) {
      const parsed = JSON.parse(stored);
      return parsed?.state?.token ?? parsed?.token ?? null;
    }
  } catch {
    // ignore
  }
  return null;
}

async function handleResponse<T>(response: Response, schema?: z.ZodType<T>): Promise<T> {
  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new DisruptionApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new DisruptionApiError('UNKNOWN_ERROR', response.statusText || 'Unexpected error', response.status);
  }

  if (schema) {
    return schema.parse(data);
  }
  return data as T;
}

function authHeaders(): HeadersInit {
  const token = getAuthToken();
  const headers: HeadersInit = {
    'Content-Type': 'application/json',
    Accept: 'application/json',
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  return headers;
}

export async function getDisruptions(status?: DisruptionStatus): Promise<Disruption[]> {
  const params = status ? `?status=${status}` : '';
  const response = await fetch(`/api/v1/disruptions${params}`, {
    method: 'GET',
    headers: authHeaders(),
  });
  const data = await handleResponse(response);
  return z.array(DisruptionSchema).parse(data);
}

export async function getDisruption(id: string): Promise<Disruption> {
  const response = await fetch(`/api/v1/disruptions/${id}`, {
    method: 'GET',
    headers: authHeaders(),
  });
  return handleResponse(response, DisruptionSchema);
}

export async function getDisruptionHistory(id: string): Promise<DisruptionHistoryEntry[]> {
  const response = await fetch(`/api/v1/disruptions/${id}/history`, {
    method: 'GET',
    headers: authHeaders(),
    cache: 'no-store',
  });
  const data = await handleResponse(response);
  return z.array(DisruptionHistoryEntrySchema).parse(data);
}

export async function createDisruption(dto: CreateDisruptionRequest): Promise<Disruption> {
  const response = await fetch('/api/v1/disruptions', {
    method: 'POST',
    headers: authHeaders(),
    body: JSON.stringify(dto),
  });
  return handleResponse(response, DisruptionSchema);
}

export async function updateDisruption(id: string, dto: UpdateDisruptionRequest): Promise<Disruption> {
  const response = await fetch(`/api/v1/disruptions/${id}`, {
    method: 'PATCH',
    headers: authHeaders(),
    body: JSON.stringify(dto),
  });
  return handleResponse(response, DisruptionSchema);
}

export async function resolveDisruption(id: string): Promise<Disruption> {
  const response = await fetch(`/api/v1/disruptions/${id}/resolve`, {
    method: 'POST',
    headers: authHeaders(),
  });
  return handleResponse(response, DisruptionSchema);
}
