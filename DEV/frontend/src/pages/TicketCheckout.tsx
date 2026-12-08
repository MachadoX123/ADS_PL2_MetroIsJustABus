import React, { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { useAuthStore } from '../features/auth/useAuthStore';
import { TicketingApiError } from '../features/ticketing/ticketingApi';
import { TicketingToast, type ToastMessage } from '../features/ticketing/components/TicketingToast';
import { usePurchaseTicket, useTicketCatalogue } from '../features/ticketing/ticketingHooks';
import { clearPurchaseIntent, getOrCreatePurchaseIntent, getPurchaseIntent } from '../features/ticketing/purchaseIntent';
import { formatFare, formatValidityPolicy } from '../features/ticketing/presentation';
import type { PurchaseResult } from '../features/ticketing/ticketingSchemas';

export function TicketCheckout() {
  const { ticketTypeId } = useParams<{ ticketTypeId: string }>();
  const user = useAuthStore((state) => state.user);
  const catalogue = useTicketCatalogue();
  const mutation = usePurchaseTicket();
  const [result, setResult] = useState<PurchaseResult | null>(null);
  const [failure, setFailure] = useState<TicketingApiError | null>(null);
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const [reconfirmKey, setReconfirmKey] = useState<string | null>(null);
  const [refreshingFare, setRefreshingFare] = useState(false);
  const type = catalogue.data?.find((item) => item.id === ticketTypeId);
  const savedKey = user && ticketTypeId ? getPurchaseIntent(user.id, ticketTypeId) : null;
  const validityLabel = formatValidityPolicy(type?.validityPolicy ?? null);
  const completed = result?.purchaseStatus === 'COMPLETED' && Boolean(result.ticketId);
  const pending = result?.httpStatus === 202 || (result !== null && !completed);
  const definiteFailure = failure?.code === 'PAYMENT_REJECTED' || failure?.code === 'PAYMENT_COMPENSATED';
  const expectedFare = type && catalogue.isSuccess && (!savedKey || savedKey === reconfirmKey)
    ? { amount: type.price, currency: type.currency } : null;
  const fare = result ? formatFare(result.amount, result.currency)
    : expectedFare ? formatFare(expectedFare.amount, expectedFare.currency) : null;
  const busy = mutation.isPending || refreshingFare;

  const submit = async () => {
    if (!ticketTypeId || !user || (!expectedFare && !savedKey) || busy || completed || definiteFailure) return;
    const key = savedKey ?? getOrCreatePurchaseIntent(user.id, ticketTypeId);
    setReconfirmKey(null);
    setFailure(null);
    setToast(null);
    try {
      const response = await mutation.mutateAsync(expectedFare
        ? { ticketTypeId, idempotencyKey: key, mode: 'CONFIRM', expectedFare }
        : { ticketTypeId, idempotencyKey: key, mode: 'REPLAY' });
      setResult(response);
      if (response.purchaseStatus === 'COMPLETED' && response.ticketId) {
        clearPurchaseIntent(user.id, ticketTypeId);
        setToast({ text: 'Your ticket was purchased successfully.', variant: 'success' });
      } else {
        setToast({ text: 'The purchase is pending. No ticket has been confirmed yet.', variant: 'default' });
      }
    } catch (error) {
      const apiError = error instanceof TicketingApiError
        ? error : new TicketingApiError('UNKNOWN_ERROR', 'The purchase could not be confirmed.', 0);
      const purchaseMissing = !expectedFare && apiError.status === 404 && apiError.code === 'PURCHASE_NOT_FOUND';
      const fareChanged = expectedFare && apiError.status === 409 && apiError.code === 'FARE_CHANGED';
      setFailure(apiError);
      setToast({
        text: apiError.code === 'PAYMENT_REJECTED' ? 'Payment was rejected. No ticket was issued.'
          : apiError.code === 'PAYMENT_COMPENSATED' ? 'Payment was reversed. No ticket was issued.'
            : apiError.code === 'NETWORK_ERROR' ? 'Connection lost. The payment outcome is unknown.'
              : apiError.message,
        variant: purchaseMissing || apiError.code === 'NETWORK_ERROR' ? 'default' : 'destructive',
      });
      if (purchaseMissing || fareChanged) {
        setResult(null);
        setRefreshingFare(true);
        const refreshed = await catalogue.refetch();
        if (refreshed.isSuccess) setReconfirmKey(key);
        setRefreshingFare(false);
      }
    }
  };

  const startNewPurchase = () => {
    if (user && type) clearPurchaseIntent(user.id, type.id);
    setFailure(null);
    setResult(null);
    setToast(null);
    mutation.reset();
  };

  return (
    <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center bg-gray-50 px-4 py-12 sm:px-6 lg:px-8">
      <div className="max-w-md w-full space-y-6 bg-white p-8 rounded-xl shadow-sm border border-gray-200">
        <div className="text-center space-y-2">
          <h1 className="text-2xl font-bold tracking-tight text-gray-900">Confirm Purchase</h1>
          <p className="text-sm text-gray-600">Review your ticket before confirming.</p>
        </div>
        {catalogue.isPending && <p role="status" className="text-sm text-gray-600">Loading ticket details...</p>}
        {catalogue.isError && <Alert variant="destructive"><AlertDescription>Unable to load the ticket catalogue.</AlertDescription></Alert>}
        {catalogue.isSuccess && !type && <Alert variant="destructive"><AlertDescription>This ticket type is not available.</AlertDescription></Alert>}
        {(type || savedKey || result || failure) && (
          <div className="space-y-4">
            <div className="rounded-lg border border-gray-200 p-4 space-y-2 text-sm">
              <div className="flex items-center justify-between gap-3">
                <strong className="text-gray-900">{type?.name ?? 'Existing purchase'}</strong>
                {fare && <span className="text-lg font-bold text-gray-900">{fare}</span>}
              </div>
              {type && type.journeyLimit !== null && <p className="text-gray-600">{type.journeyLimit} {type.journeyLimit === 1 ? 'journey' : 'journeys'}</p>}
              {validityLabel && <p className="text-gray-600">{validityLabel}</p>}
            </div>
            {completed && (
              <Alert variant="success" data-testid="purchase-completed">
                <AlertDescription>Purchase completed. Your ticket has been issued.</AlertDescription>
              </Alert>
            )}
            {pending && (
              <Alert data-testid="purchase-pending">
                <AlertDescription>
                  Your purchase is pending or requires reconciliation. No ticket is confirmed yet.
                  Checking again uses the same purchase operation; it does not create a new payment.
                </AlertDescription>
              </Alert>
            )}
            {failure && (
              <Alert variant="destructive" data-testid="purchase-failure">
                <AlertDescription>
                  {failure.code === 'PAYMENT_REJECTED' ? 'Payment was rejected. No ticket was issued.'
                    : failure.code === 'PAYMENT_COMPENSATED' ? 'Payment was reversed. No ticket was issued.'
                      : failure.code === 'NETWORK_ERROR'
                        ? 'The connection failed, so the payment outcome is unknown. Check the purchase to see its status.'
                        : failure.message}
                </AlertDescription>
              </Alert>
            )}
            {completed ? (
              <Link to="/tickets" className="block text-center text-sm text-blue-600 hover:underline font-medium">View My Tickets</Link>
            ) : definiteFailure ? (
              type && <Button type="button" className="w-full" onClick={startNewPurchase}>Start a new purchase</Button>
            ) : (
              (expectedFare || savedKey) && (
                <Button type="button" className="w-full" disabled={busy} onClick={() => void submit()}>
                  {busy ? 'Processing...' : expectedFare ? 'Confirm purchase' : 'Check purchase'}
                </Button>
              )
            )}
          </div>
        )}
        <div className="text-center text-xs text-gray-500 pt-2">
          <Link to="/tickets/catalogue" className="text-blue-600 hover:underline font-medium">Back to ticket catalogue</Link>
        </div>
      </div>
      <TicketingToast message={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}
