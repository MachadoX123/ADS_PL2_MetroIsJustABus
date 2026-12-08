import { describe, it, expect, vi, beforeEach } from 'vitest';
import {
  getDisruptions,
  getDisruption,
  getDisruptionHistory,
  createDisruption,
  updateDisruption,
  resolveDisruption,
  DisruptionApiError,
} from '../disruptionApi';
import type { Disruption } from '../../../types/disruption';

const mockDisruption: Disruption = {
  id: 'a0e8400e-29b4-41d4-a716-446655440001',
  type: 'DELAY',
  message: 'Test delay',
  scopeType: 'LINE',
  lineId: '660e8400-e29b-41d4-a716-446655440001',
  lineName: 'Blue Line',
  stopIds: null,
  stopNames: null,
  plannedTripId: null,
  plannedTripLabel: null,
  startTime: null,
  endTime: null,
  status: 'ACTIVE',
  resolvedAt: null,
  createdBy: 'a0e8400e-29b4-41d4-a716-446655440099',
  createdAt: '2026-11-28T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

const fetchMock = vi.fn();

vi.stubGlobal('fetch', fetchMock);

function mockResponse(status: number, body: unknown) {
  fetchMock.mockResolvedValueOnce({
    ok: status >= 200 && status < 300,
    status,
    statusText: status === 200 ? 'OK' : 'Error',
    json: () => Promise.resolve(body),
  } as Response);
}

describe('disruptionApi (TASK-DIS-14)', () => {
  beforeEach(() => {
    localStorage.clear();
    fetchMock.mockReset();
  });

  it('getDisruptions_returnsParsedArray', async () => {
    mockResponse(200, [mockDisruption]);
    const result = await getDisruptions();
    expect(result).toHaveLength(1);
    expect(result[0].type).toBe('DELAY');
    expect(result[0].lineName).toBe('Blue Line');
  });

  it('getDisruptions_withStatus_appendsQueryParam', async () => {
    mockResponse(200, []);
    await getDisruptions('ACTIVE');
    expect(fetchMock.mock.calls[0][0]).toContain('?status=ACTIVE');
  });

  it('getDisruption_returnsSingleDisruption', async () => {
    mockResponse(200, mockDisruption);
    const result = await getDisruption(mockDisruption.id);
    expect(result.id).toBe(mockDisruption.id);
    expect(result.status).toBe('ACTIVE');
  });

  it('getDisruptionHistory_returnsOrderedRevisionArray', async () => {
    mockResponse(200, [
      {
        id: '11111111-1111-4111-8111-111111111111',
        disruptionId: mockDisruption.id,
        version: 1,
        eventType: 'CREATED',
        type: 'DELAY',
        message: 'Initial delay',
        scopeType: 'LINE',
        lineId: mockDisruption.lineId,
        lineName: 'Blue Line',
        stopIds: null,
        plannedTripId: null,
        plannedTripLabel: null,
        startTime: null,
        endTime: null,
        status: 'ACTIVE',
        resolvedAt: null,
        changedBy: mockDisruption.createdBy,
        changedAt: '2026-11-28T10:00:00Z',
      },
    ]);
    const result = await getDisruptionHistory(mockDisruption.id);
    expect(result).toHaveLength(1);
    expect(result[0].version).toBe(1);
    expect(result[0].eventType).toBe('CREATED');
    expect(fetchMock.mock.calls[0][0]).toBe(`/api/v1/disruptions/${mockDisruption.id}/history`);
  });

  it('createDisruption_postsAndReturnsDisruption', async () => {
    mockResponse(200, mockDisruption);
    const result = await createDisruption({
      type: 'DELAY',
      message: 'Test delay',
      scopeType: 'LINE',
      lineId: '660e8400-e29b-41d4-a716-446655440001',
    });
    expect(result.type).toBe('DELAY');
    expect(fetchMock.mock.calls[0][0]).toBe('/api/v1/disruptions');
    expect(JSON.parse(fetchMock.mock.calls[0][1].body as string).type).toBe('DELAY');
  });

  it('updateDisruption_patchesAndReturnsDisruption', async () => {
    mockResponse(200, { ...mockDisruption, message: 'Updated' });
    const result = await updateDisruption(mockDisruption.id, { message: 'Updated' });
    expect(result.message).toBe('Updated');
    expect(fetchMock.mock.calls[0][0]).toBe(`/api/v1/disruptions/${mockDisruption.id}`);
  });

  it('resolveDisruption_postsToResolveEndpoint', async () => {
    mockResponse(200, { ...mockDisruption, status: 'RESOLVED' });
    const result = await resolveDisruption(mockDisruption.id);
    expect(result.status).toBe('RESOLVED');
    expect(fetchMock.mock.calls[0][0]).toBe(`/api/v1/disruptions/${mockDisruption.id}/resolve`);
  });

  it('errorResponse_throwsDisruptionApiErrorWithCode', async () => {
    mockResponse(400, { error: { code: 'INVALID_SCOPE', message: 'lineId required' } });
    await expect(getDisruptions()).rejects.toMatchObject({ code: 'INVALID_SCOPE', status: 400 });
  });

  it('errorResponse_withoutErrorBody_throwsGenericError', async () => {
    mockResponse(500, null);
    await expect(getDisruptions()).rejects.toMatchObject({ code: 'UNKNOWN_ERROR', status: 500 });
  });

  it('authHeaders_includesBearerToken_whenLoggedIn', async () => {
    localStorage.setItem('auth-storage', JSON.stringify({ state: { token: 'test-jwt-token' } }));
    mockResponse(200, []);
    await getDisruptions();
    const headers = fetchMock.mock.calls[0][1].headers as Record<string, string>;
    expect(headers['Authorization']).toBe('Bearer test-jwt-token');
  });
});
