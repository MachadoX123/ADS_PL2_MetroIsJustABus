import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getMyTickets, getTicketCatalogue, purchaseTicket, TicketingApiError } from '../ticketingApi';

const ticketTypeId = '21111111-1111-4111-8111-111111111111';
const purchaseId = '32222222-2222-4222-8222-222222222222';
const ticketId = '43333333-3333-4333-8333-333333333333';
const replay = { ticketTypeId, idempotencyKey: 'same-key', mode: 'REPLAY' } as const;

function response(status: number, data: unknown): Response {
  return { ok: status >= 200 && status < 300, status, json: async () => data } as Response;
}

describe('TASK-TKP-14 Ticketing API contracts', () => {
  beforeEach(() => vi.restoreAllMocks());

  it('catalogue_get_readsConfiguredPricesWithoutAuth', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(200, [{
      id: ticketTypeId, code: 'SINGLE', name: 'Single Journey', price: '1.50', currency: 'EUR',
      journeyLimit: 1, validityPolicy: 'First validation',
    }]));
    const data = await getTicketCatalogue();
    expect(data).toHaveLength(1);
    expect(data[0].price).toBe('1.50');
    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/ticketing/ticket-types', expect.objectContaining({
      headers: { Accept: 'application/json' },
    }));
  });

  it('purchase_confirm_sendsJwtAndIdempotencyKeyWithExpectedFare', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(201, {
      purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR',
    }));
    const expectedFare = { amount: '1.50', currency: 'EUR' };
    const purchase = await purchaseTicket('sample-jwt', {
      ticketTypeId, mode: 'CONFIRM', idempotencyKey: 'original-operation-key', expectedFare,
    });
    expect(purchase.httpStatus).toBe(201);
    expect(purchase.ticketId).toBe(ticketId);
    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/ticketing/purchases/checkout', expect.objectContaining({
      method: 'POST', body: JSON.stringify({ ticketTypeId, mode: 'CONFIRM', expectedFare }),
      headers: expect.objectContaining({ Authorization: 'Bearer sample-jwt', 'Idempotency-Key': 'original-operation-key' }),
    }));
  });

  it('pendingPurchase_returns202WithoutInventingATicket', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(202, {
      purchaseId, purchaseStatus: 'PAYMENT_UNKNOWN', ticketId: null, ticketState: null, amount: '1.50', currency: 'EUR',
    }));
    const result = await purchaseTicket('sample-jwt', replay);
    expect(result.httpStatus).toBe(202);
    expect(result.ticketId).toBeNull();
    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/ticketing/purchases/checkout', expect.objectContaining({
      method: 'POST', body: JSON.stringify({ ticketTypeId, mode: 'REPLAY' }),
      headers: expect.objectContaining({ 'Idempotency-Key': 'same-key' }),
    }));
  });

  it('rejectedPayment_parsesStandardApiError', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(422, {
      error: { code: 'PAYMENT_REJECTED', message: 'Payment was rejected' },
    }));
    await expect(purchaseTicket('sample-jwt', replay))
      .rejects.toMatchObject({ code: 'PAYMENT_REJECTED', status: 422 });
  });

  it('networkFailure_doesNotClaimPaymentWasRejected', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    await expect(purchaseTicket('sample-jwt', replay))
      .rejects.toMatchObject({ code: 'NETWORK_ERROR', status: 0 });
  });

  it('malformedSuccessResponse_isRejectedByZod', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(201, { purchaseStatus: 'COMPLETED' }));
    await expect(purchaseTicket('sample-jwt', replay))
      .rejects.toBeInstanceOf(TicketingApiError);
  });

  it('myTickets_usesOnlyBearerAuthenticationAndParsesNullableDates', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValue(response(200, [{
      ticketId, ticketTypeId, ticketTypeName: 'Single Journey', state: 'COMPRADO',
      remainingJourneys: 1, firstValidatedAt: null, expiresAt: null,
    }]));
    const data = await getMyTickets('sample-jwt');
    expect(data).toHaveLength(1);
    expect(data[0].firstValidatedAt).toBeNull();
    expect(fetchSpy).toHaveBeenCalledWith('/api/v1/ticketing/tickets', expect.objectContaining({
      headers: { Accept: 'application/json', Authorization: 'Bearer sample-jwt' },
    }));
  });
});
