import { z } from 'zod';
import { ApiErrorResponseSchema } from '../../types/auth';
import {
  TicketCatalogueSchema, PurchaseResponseSchema, MyTicketsSchema,
  type TicketType, type PurchaseResult, type TicketSummary,
} from './ticketingSchemas';

const ROOT = '/api/v1/ticketing';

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
    throw new TicketingApiError('NETWORK_ERROR', 'Could not confirm the server response. The purchase may still be processing.', 0);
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

export async function getMyTickets(token: string): Promise<TicketSummary[]> {
  const { data } = await request(`${ROOT}/tickets`, MyTicketsSchema, {
    headers: { Accept: 'application/json', Authorization: `Bearer ${token}` },
  });
  return data;
}

export interface PurchaseVariables {
  ticketTypeId: string;
  idempotencyKey: string;
}

export async function purchaseTicket(token: string, variables: PurchaseVariables): Promise<PurchaseResult> {
  const { data, status } = await request(`${ROOT}/purchases`, PurchaseResponseSchema, {
    method: 'POST',
    headers: {
      Accept: 'application/json', 'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
      'Idempotency-Key': variables.idempotencyKey,
    },
    body: JSON.stringify({ ticketTypeId: variables.ticketTypeId }),
  });
  return { ...data, httpStatus: status };
}
