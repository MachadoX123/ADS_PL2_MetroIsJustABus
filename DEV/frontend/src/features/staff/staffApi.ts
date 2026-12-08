import { z } from 'zod';
import {
  DisruptionHistoryEntrySchema,
  type DisruptionHistoryEntry,
  type DisruptionHistoryEventType,
} from '../../types/disruption';

export interface StaffOverview {
  operatorId: string;
  name: string | null;
  email: string;
  role: string;
  sections: string[];
}

export const TicketValidationHistoryItemSchema = z.object({
  validationId: z.string().uuid(),
  ticketId: z.string().uuid(),
  ticketTypeCode: z.string().nullable(),
  ticketTypeName: z.string().nullable(),
  occurrenceId: z.string().uuid(),
  plannedTripId: z.string().uuid(),
  serviceDate: z.string(),
  operatorId: z.string().uuid(),
  validatedAt: z.string(),
  outcome: z.string(),
});

export type TicketValidationHistoryItem = z.infer<typeof TicketValidationHistoryItemSchema>;

export interface DisruptionHistoryFilters {
  disruptionId?: string;
  eventType?: DisruptionHistoryEventType;
  from?: string;
  to?: string;
  limit?: number;
}

export interface ValidationHistoryFilters {
  ticketId?: string;
  plannedTripId?: string;
  serviceDate?: string;
  from?: string;
  to?: string;
  limit?: number;
}

export class StaffApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'StaffApiError';
    this.code = code;
    this.status = status;
  }
}

async function parseErrorResponse(response: Response, fallbackMessage: string): Promise<never> {
  const data = await response.json().catch(() => null);
  const code = data?.error?.code || 'UNKNOWN_ERROR';
  const message = data?.error?.message || fallbackMessage;
  throw new StaffApiError(code, message, response.status);
}

export async function getStaffOverview(token: string): Promise<StaffOverview> {
  const response = await fetch('/api/v1/staff/overview', {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
    },
  });

  if (!response.ok) {
    await parseErrorResponse(response, 'Unable to load staff overview');
  }

  const data = await response.json().catch(() => null);
  if (!data || !Array.isArray(data.sections)) {
    throw new StaffApiError('INVALID_RESPONSE', 'Invalid response from staff API', response.status);
  }

  return data as StaffOverview;
}

export async function getStaffDisruptionHistory(
  token: string,
  filters: DisruptionHistoryFilters = {}
): Promise<DisruptionHistoryEntry[]> {
  const params = new URLSearchParams();
  if (filters.disruptionId) params.set('disruptionId', filters.disruptionId);
  if (filters.eventType) params.set('eventType', filters.eventType);
  if (filters.from) params.set('from', filters.from);
  if (filters.to) params.set('to', filters.to);
  if (filters.limit !== undefined) params.set('limit', String(filters.limit));

  const query = params.toString();
  const response = await fetch(`/api/v1/staff/history/disruptions${query ? `?${query}` : ''}`, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
    },
    cache: 'no-store',
  });

  if (!response.ok) {
    await parseErrorResponse(response, 'Unable to load disruption history');
  }

  const data = await response.json().catch(() => null);
  const parsed = z.array(DisruptionHistoryEntrySchema).safeParse(data);
  if (!parsed.success) {
    throw new StaffApiError('INVALID_RESPONSE', 'Invalid disruption history payload', response.status);
  }
  return parsed.data;
}

export async function getStaffValidationHistory(
  token: string,
  filters: ValidationHistoryFilters = {}
): Promise<TicketValidationHistoryItem[]> {
  const params = new URLSearchParams();
  if (filters.ticketId) params.set('ticketId', filters.ticketId);
  if (filters.plannedTripId) params.set('plannedTripId', filters.plannedTripId);
  if (filters.serviceDate) params.set('serviceDate', filters.serviceDate);
  if (filters.from) params.set('from', filters.from);
  if (filters.to) params.set('to', filters.to);
  if (filters.limit !== undefined) params.set('limit', String(filters.limit));

  const query = params.toString();
  const response = await fetch(`/api/v1/ticketing/validations${query ? `?${query}` : ''}`, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'application/json',
    },
    cache: 'no-store',
  });

  if (!response.ok) {
    await parseErrorResponse(response, 'Unable to load validation history');
  }

  const data = await response.json().catch(() => null);
  const parsed = z.array(TicketValidationHistoryItemSchema).safeParse(data);
  if (!parsed.success) {
    throw new StaffApiError('INVALID_RESPONSE', 'Invalid validation history payload', response.status);
  }
  return parsed.data;
}
