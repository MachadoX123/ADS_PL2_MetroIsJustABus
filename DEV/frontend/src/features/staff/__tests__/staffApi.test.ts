import { describe, it, expect, vi, beforeEach } from 'vitest';
import {
  getStaffDisruptionHistory,
  getStaffValidationHistory,
  StaffApiError,
} from '../staffApi';

const fetchMock = vi.fn();
vi.stubGlobal('fetch', fetchMock);

function mockJsonResponse(status: number, body: unknown) {
  fetchMock.mockResolvedValueOnce({
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(body),
  } as Response);
}

describe('staffApi (RF-056)', () => {
  beforeEach(() => {
    fetchMock.mockReset();
  });

  it('getStaffDisruptionHistory_withFilters_sendsBearerTokenAndParsesEntries', async () => {
    mockJsonResponse(200, [
      {
        id: '11111111-1111-4111-8111-111111111111',
        disruptionId: '22222222-2222-4222-8222-222222222222',
        version: 2,
        eventType: 'UPDATED',
        type: 'DELAY',
        message: 'Delay increased to 20 min',
        scopeType: 'LINE',
        lineId: '33333333-3333-4333-8333-333333333333',
        lineName: 'Blue Line',
        stopIds: null,
        plannedTripId: null,
        plannedTripLabel: null,
        startTime: null,
        endTime: null,
        status: 'ACTIVE',
        resolvedAt: null,
        changedBy: '44444444-4444-4444-8444-444444444444',
        changedAt: '2026-12-08T10:15:00Z',
      },
    ]);

    const entries = await getStaffDisruptionHistory('staff-jwt', {
      eventType: 'UPDATED',
      limit: 25,
    });

    expect(entries).toHaveLength(1);
    expect(entries[0].eventType).toBe('UPDATED');
    expect(entries[0].version).toBe(2);
    expect(fetchMock.mock.calls[0][0]).toBe('/api/v1/staff/history/disruptions?eventType=UPDATED&limit=25');
    expect(fetchMock.mock.calls[0][1].headers).toMatchObject({
      Authorization: 'Bearer staff-jwt',
    });
  });

  it('getStaffDisruptionHistory_forbidden403_throwsStaffApiError', async () => {
    mockJsonResponse(403, {
      error: { code: 'FORBIDDEN', message: 'Insufficient permissions to access this resource' },
    });

    await expect(getStaffDisruptionHistory('passenger-jwt')).rejects.toMatchObject({
      name: 'StaffApiError',
      code: 'FORBIDDEN',
      status: 403,
    });
  });

  it('getStaffValidationHistory_withServiceDate_sendsBearerTokenAndParsesItems', async () => {
    mockJsonResponse(200, [
      {
        validationId: '55555555-5555-4555-8555-555555555555',
        ticketId: '66666666-6666-4666-8666-666666666666',
        ticketTypeCode: 'SINGLE_JOURNEY',
        ticketTypeName: 'Single Journey',
        occurrenceId: '77777777-7777-4777-8777-777777777777',
        plannedTripId: '88888888-8888-4888-8888-888888888888',
        serviceDate: '2026-12-08',
        operatorId: '99999999-9999-4999-8999-999999999999',
        validatedAt: '2026-12-08T09:00:00Z',
        outcome: 'ACCEPTED',
      },
    ]);

    const items = await getStaffValidationHistory('staff-jwt', {
      serviceDate: '2026-12-08',
      limit: 50,
    });

    expect(items).toHaveLength(1);
    expect(items[0].ticketTypeName).toBe('Single Journey');
    expect(items[0].outcome).toBe('ACCEPTED');
    expect(fetchMock.mock.calls[0][0]).toBe('/api/v1/ticketing/validations?serviceDate=2026-12-08&limit=50');
    expect(fetchMock.mock.calls[0][1].headers).toMatchObject({
      Authorization: 'Bearer staff-jwt',
    });
  });

  it('getStaffValidationHistory_unauthorized401_throwsStaffApiError', async () => {
    mockJsonResponse(401, {
      error: { code: 'UNAUTHORIZED', message: 'Authentication is required' },
    });

    await expect(getStaffValidationHistory('')).rejects.toBeInstanceOf(StaffApiError);
  });
});
