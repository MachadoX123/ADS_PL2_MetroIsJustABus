import { z } from 'zod';
import { StaffApiError } from '../staffApi';

const lineSchema = z.object({
  id: z.string().uuid(),
  name: z.string(),
  description: z.string().nullable(),
  isActive: z.boolean(),
});

const stopSchema = lineSchema.extend({
  latitude: z.number(),
  longitude: z.number(),
});

const lineStopSchema = z.object({
  stopId: z.string().uuid(),
  stopName: z.string(),
  sequenceNumber: z.number().int(),
});

const conflictSchema = z.object({
  id: z.string().uuid(),
  scheduleId: z.string().uuid(),
  tripNumber: z.string(),
});

const errorSchema = z.object({
  error: z.object({
    code: z.string(),
    message: z.string(),
    details: z.object({ conflictingTrips: z.array(conflictSchema) }).optional(),
  }),
});

export type StaffLine = z.infer<typeof lineSchema>;
export type StaffStop = z.infer<typeof stopSchema>;
export type LineFields = { name: string; description: string; isActive: boolean };
export type StopFields = LineFields & { latitude: number; longitude: number };

export function readNetworkFields(form: FormData): LineFields {
  return {
    name: String(form.get('name') ?? '').trim(),
    description: String(form.get('description') ?? ''),
    isActive: form.has('isActive'),
  };
}

export class StaffNetworkApiError extends StaffApiError {
  constructor(code: string, message: string, status: number,
    readonly conflictingTrips: z.infer<typeof conflictSchema>[] = []) {
    super(code, message, status);
  }
}

export async function requestStaffNetwork<T>(path: string, token: string, schema: z.ZodType<T>, options: RequestInit = {}): Promise<T> {
  const headers = new Headers({ Authorization: `Bearer ${token}`, Accept: 'application/json' });
  if (options.body) {
    headers.set('Content-Type', 'application/json');
  }
  const response = await fetch(`/api/v1/staff${path}`, { ...options, headers });
  const body: unknown = await response.json().catch(() => null);

  if (!response.ok) {
    const failure = errorSchema.safeParse(body);
    if (failure.success) {
      const { code, message, details } = failure.data.error;
      throw new StaffNetworkApiError(code, message, response.status, details?.conflictingTrips);
    }
    throw new StaffApiError('UNKNOWN_ERROR', 'The network request could not be completed.', response.status);
  }

  const result = schema.safeParse(body);
  if (!result.success) {
    throw new StaffApiError('INVALID_RESPONSE', 'Invalid response from the network API.', response.status);
  }
  return result.data;
}

export const staffNetworkApi = {
  listLines: (token: string, signal?: AbortSignal) =>
    requestStaffNetwork('/lines', token, z.array(lineSchema), { signal }),
  createLine: (token: string, fields: LineFields & { stopIds: string[] }) =>
    requestStaffNetwork('/lines', token, lineSchema, { method: 'POST', body: JSON.stringify(fields) }),
  updateLine: (token: string, id: string, fields: LineFields) =>
    requestStaffNetwork(`/lines/${id}`, token, lineSchema, { method: 'PATCH', body: JSON.stringify(fields) }),
  listLineStops: (token: string, id: string, signal?: AbortSignal) =>
    requestStaffNetwork(`/lines/${id}/stops`, token, z.array(lineStopSchema), { signal }),
  replaceLineStops: (token: string, id: string, stopIds: string[]) =>
    requestStaffNetwork(`/lines/${id}/stops`, token, z.array(lineStopSchema), { method: 'PUT', body: JSON.stringify({ stopIds }) }),
  listStops: (token: string, signal?: AbortSignal) =>
    requestStaffNetwork('/stops', token, z.array(stopSchema), { signal }),
  createStop: (token: string, fields: StopFields) =>
    requestStaffNetwork('/stops', token, stopSchema, { method: 'POST', body: JSON.stringify(fields) }),
  updateStop: (token: string, id: string, fields: StopFields) =>
    requestStaffNetwork(`/stops/${id}`, token, stopSchema, { method: 'PATCH', body: JSON.stringify(fields) }),
};
