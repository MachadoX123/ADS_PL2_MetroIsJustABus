import type {
  Line,
  LineSummary,
  Stop,
  StopSummary,
  Schedule,
  ScheduleSummary,
  DayOfWeek,
  OperationalCondition,
  ApiErrorResponse,
} from '../../types/network';

export class NetworkApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'NetworkApiError';
    this.code = code;
    this.status = status;
  }
}

// Line API functions
async function fetchLines<T>(endpoint: string): Promise<T> {
  const response = await fetch(`/api/v1/lines${endpoint}`, {
    method: 'GET',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new NetworkApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new NetworkApiError(
      'UNKNOWN_ERROR',
      response.statusText || 'An unexpected error occurred',
      response.status
    );
  }

  return data as T;
}

export async function getAllLines(): Promise<LineSummary[]> {
  return fetchLines<LineSummary[]>('');
}

export async function getAllLinesWithDetails(): Promise<Line[]> {
  return fetchLines<Line[]>('/full');
}

export async function getLineById(id: string): Promise<Line> {
  return fetchLines<Line>(`/${id}`);
}

export async function getLineByIdSummary(id: string): Promise<LineSummary> {
  return fetchLines<LineSummary>(`/${id}/summary`);
}

export async function searchLinesByName(name: string): Promise<LineSummary[]> {
  return fetchLines<LineSummary[]>(`/search?name=${encodeURIComponent(name)}`);
}

// Stop API functions
async function fetchStops<T>(endpoint: string): Promise<T> {
  const response = await fetch(`/api/v1/stops${endpoint}`, {
    method: 'GET',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new NetworkApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new NetworkApiError(
      'UNKNOWN_ERROR',
      response.statusText || 'An unexpected error occurred',
      response.status
    );
  }

  return data as T;
}

export async function getAllStops(): Promise<StopSummary[]> {
  return fetchStops<StopSummary[]>('');
}

export async function getAllStopsWithDetails(): Promise<Stop[]> {
  return fetchStops<Stop[]>('/full');
}

export async function getStopById(id: string): Promise<Stop> {
  return fetchStops<Stop>(`/${id}`);
}

export async function getStopsByLineId(lineId: string): Promise<Stop[]> {
  return fetchStops<Stop[]>(`/by-line/${lineId}`);
}

export async function getLineIdsByStopId(stopId: string): Promise<string[]> {
  return fetchStops<string[]>(`/${stopId}/lines`);
}

export async function searchStopsByName(name: string): Promise<StopSummary[]> {
  return fetchStops<StopSummary[]>(`/search?name=${encodeURIComponent(name)}`);
}

// Schedule API functions
async function fetchSchedules<T>(lineId: string, endpoint: string): Promise<T> {
  const response = await fetch(`/api/v1/lines/${lineId}/schedules${endpoint}`, {
    method: 'GET',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'application/json',
    },
  });

  const data = await response.json().catch(() => null);

  if (!response.ok) {
    const parsedError = ApiErrorResponseSchema.safeParse(data);
    if (parsedError.success) {
      throw new NetworkApiError(
        parsedError.data.error.code,
        parsedError.data.error.message,
        response.status
      );
    }
    throw new NetworkApiError(
      'UNKNOWN_ERROR',
      response.statusText || 'An unexpected error occurred',
      response.status
    );
  }

  return data as T;
}

export async function getSchedulesByLineId(lineId: string): Promise<ScheduleSummary[]> {
  return fetchSchedules<ScheduleSummary[]>(lineId, '');
}

export async function getSchedulesByLineIdWithDetails(lineId: string): Promise<Schedule[]> {
  return fetchSchedules<Schedule[]>(lineId, '/full');
}

export async function getScheduleById(lineId: string, scheduleId: string): Promise<Schedule> {
  return fetchSchedules<Schedule>(lineId, `/${scheduleId}`);
}

export async function getSchedulesByCondition(
  lineId: string,
  dayOfWeek: DayOfWeek,
  operationalCondition: OperationalCondition = 'NORMAL'
): Promise<Schedule[]> {
  return fetchSchedules<Schedule[]>(
    lineId,
    `/by-condition?dayOfWeek=${dayOfWeek}&operationalCondition=${operationalCondition}`
  );
}

// Re-export types
import { ApiErrorResponseSchema } from '../../types/network';
