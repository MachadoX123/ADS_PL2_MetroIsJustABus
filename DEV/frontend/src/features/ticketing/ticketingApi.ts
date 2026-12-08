import { z } from 'zod';
import { ApiErrorResponseSchema } from '../../types/auth';
import {
  TicketCatalogueSchema, PurchaseResponseSchema, MyTicketsSchema, StaffTicketTypeSchema, ValidationActivitySchema,
  type TicketType, type PurchaseResult, type TicketSummary, type StaffTicketType, type StaffTicketTypeFields,
  type ValidationActivity,
} from './ticketingSchemas';

const ROOT = '/api/v1/ticketing';
const STAFF_CATALOGUE = `${ROOT}/staff/ticket-types`;

export class TicketingApiError extends Error {
  constructor(public readonly code: string, message: string, public readonly status: number) {
    super(message);
    this.name = 'TicketingApiError';
  }
}

async function request<T>(url: string, schema: z.ZodType<T>, init?: RequestInit): Promise<{ data: T; status: number }> {
  let response: Response;
  try {
    response = await fetch(url, { cache: 'no-store', ...init });
  } catch {
    // Especially on POST, a network failure does not prove that the payment failed.
    const message = init?.method === 'POST'
      ? 'Could not confirm the server response. The purchase may still be processing.'
      : 'Could not reach Ticketing. Please try again.';
    throw new TicketingApiError('NETWORK_ERROR', message, 0);
  }
  const body: unknown = await response.json().catch(() => null);
  if (!response.ok) {
    const error = ApiErrorResponseSchema.safeParse(body);
    if (error.success) {
      throw new TicketingApiError(error.data.error.code, error.data.error.message, response.status);
    }
    throw new TicketingApiError('HTTP_ERROR', 'The request could not be completed.', response.status);
  }
  const parsed = schema.safeParse(body);
  if (!parsed.success) {
    throw new TicketingApiError('INVALID_RESPONSE_FORMAT', 'The server returned an unexpected response.', response.status);
  }
  return { data: parsed.data, status: response.status };
}

export async function getTicketCatalogue(): Promise<TicketType[]> {
  const { data } = await request(`${ROOT}/ticket-types`, TicketCatalogueSchema, {
    headers: { Accept: 'application/json' },
  });
  return data;
}

export async function getStaffTicketCatalogue(token: string, signal?: AbortSignal): Promise<StaffTicketType[]> {
  const { data } = await request(STAFF_CATALOGUE, z.array(StaffTicketTypeSchema), {
    headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
    signal,
  });
  return data;
}

export async function updateStaffTicketType(
  token: string, id: string, changes: Partial<StaffTicketTypeFields>,
): Promise<StaffTicketType> {
  const { data } = await request(`${STAFF_CATALOGUE}/${id}`, StaffTicketTypeSchema, {
    method: 'PATCH',
    headers: {
      Accept: 'application/json', 'Content-Type': 'application/json', Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify(changes),
  });
  return data;
}

export interface ValidationActivityParameters {
  from: string;
  to: string;
  lineId?: string;
  plannedTripId?: string;
  ticketTypeId?: string;
  page?: number;
  size?: number;
}

export async function getValidationActivity(
  token: string, filters: ValidationActivityParameters, signal?: AbortSignal,
): Promise<ValidationActivity> {
  const parameters = new URLSearchParams();
  for (const [field, value] of Object.entries(filters)) {
    if (value !== undefined && value !== '') parameters.set(field, String(value));
  }
  const { data } = await request(`${ROOT}/staff/validation-activity?${parameters}`, ValidationActivitySchema, {
    headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
    signal,
  });
  return data;
}

export async function getMyTickets(token: string): Promise<TicketSummary[]> {
  const { data } = await request(`${ROOT}/tickets`, MyTicketsSchema, {
    headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
  });
  return data;
}

export type PurchaseVariables = {
  ticketTypeId: string;
  idempotencyKey: string;
} & (
  | { mode: 'REPLAY' }
  | { mode: 'CONFIRM'; expectedFare: { amount: string; currency: string } }
);

export async function purchaseTicket(token: string, variables: PurchaseVariables): Promise<PurchaseResult> {
  const { idempotencyKey, ...body } = variables;
  const { data, status } = await request(`${ROOT}/purchases/checkout`, PurchaseResponseSchema, {
    method: 'POST',
    headers: {
      Accept: 'application/json', 'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
      'Idempotency-Key': idempotencyKey,
    },
    body: JSON.stringify(body),
  });
  return { ...data, httpStatus: status };
}
