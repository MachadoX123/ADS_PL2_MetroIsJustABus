import React from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useAuthStore } from '../../auth/useAuthStore';
import { TicketCatalogue } from '../../../pages/TicketCatalogue';
import { TicketCheckout } from '../../../pages/TicketCheckout';
import { MyTickets } from '../../../pages/MyTickets';
import { RequirePassenger } from '../components/RequirePassenger';
import * as api from '../ticketingApi';

vi.mock('../ticketingApi', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../ticketingApi')>();
  return {
    ...actual,
    getTicketCatalogue: vi.fn(), getMyTickets: vi.fn(), purchaseTicket: vi.fn(),
  };
});

const ticketTypeId = '21111111-1111-4111-8111-111111111111';
const purchaseId = '32222222-2222-4222-8222-222222222222';
const ticketId = '43333333-3333-4333-8333-333333333333';
const passengerId = '54444444-4444-4444-8444-444444444444';
const type = { id: ticketTypeId, code: 'SINGLE_JOURNEY', name: 'Single Journey', price: '1.50', currency: 'EUR', journeyLimit: 1, validityPolicy: 'PER_JOURNEY' };

function renderPage(path: string) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/tickets/catalogue" element={<TicketCatalogue />} />
          <Route path="/tickets/checkout/:ticketTypeId" element={<RequirePassenger><TicketCheckout /></RequirePassenger>} />
          <Route path="/tickets" element={<RequirePassenger><MyTickets /></RequirePassenger>} />
          <Route path="/login" element={<p>Sign in page</p>} />
          <Route path="/dashboard" element={<p>Dashboard page</p>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function signIn(role = 'passenger') {
  useAuthStore.getState().setAuth('jwt-for-component-tests', {
    id: passengerId, email: 'passenger@example.com', name: 'Ana Passenger', role, createdAt: '2026-11-21T12:00:00Z',
  });
}

beforeEach(() => {
  useAuthStore.getState().logout();
  localStorage.clear();
  sessionStorage.clear();
  vi.clearAllMocks();
  vi.mocked(api.getTicketCatalogue).mockResolvedValue([type]);
  vi.mocked(api.getMyTickets).mockResolvedValue([]);
});

describe('TASK-TKP-14 catalogue / checkout / My Tickets UI', () => {
  it('catalogue_displaysServerPriceAndNavigatesToCheckout', async () => {
    signIn();
    renderPage('/tickets/catalogue');
    expect(await screen.findByText('Single Journey')).toBeInTheDocument();
    expect(screen.getByText('€1.50')).toBeInTheDocument();
    expect(screen.getByText('1 journey')).toBeInTheDocument();
    expect(screen.queryByText(type.code)).not.toBeInTheDocument();
    expect(screen.queryByText(type.validityPolicy)).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Buy Single Journey' }));
    expect(await screen.findByRole('heading', { name: 'Confirm Purchase' })).toBeInTheDocument();
    expect(screen.getByText('€1.50')).toBeInTheDocument();
    expect(screen.getByText('1 journey')).toBeInTheDocument();
    expect(screen.queryByText(type.code)).not.toBeInTheDocument();
    expect(screen.queryByText(type.validityPolicy)).not.toBeInTheDocument();
  });

  it('knownValidityPolicy_hasSameReadableLabelInCatalogueAndCheckout', async () => {
    signIn();
    vi.mocked(api.getTicketCatalogue).mockResolvedValue([{
      ...type, code: 'DAILY_24H', name: 'Daily Pass', journeyLimit: null,
      validityPolicy: 'FIRST_ACCEPTED_VALIDATION',
    }]);
    renderPage('/tickets/catalogue');
    expect(await screen.findByText('Validity starts on first validation')).toBeInTheDocument();
    expect(screen.queryByText('FIRST_ACCEPTED_VALIDATION')).not.toBeInTheDocument();
    expect(screen.queryByText('DAILY_24H')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Buy Daily Pass' }));
    expect(await screen.findByRole('heading', { name: 'Confirm Purchase' })).toBeInTheDocument();
    expect(screen.getByText('Validity starts on first validation')).toBeInTheDocument();
    expect(screen.queryByText('FIRST_ACCEPTED_VALIDATION')).not.toBeInTheDocument();
  });

  it('catalogue_emptyHasNoInventedFares', async () => {
    vi.mocked(api.getTicketCatalogue).mockResolvedValue([]);
    renderPage('/tickets/catalogue');
    expect(await screen.findByText('No ticket types are available yet.')).toBeInTheDocument();
  });

  it('checkout_anonymousPassengerRedirectsToExistingLogin', async () => {
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    expect(await screen.findByText('Sign in page')).toBeInTheDocument();
    expect(api.purchaseTicket).not.toHaveBeenCalled();
  });

  it('checkout_staffCannotInitiatePassengerPurchase', async () => {
    signIn('staff');
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    expect(await screen.findByText('Dashboard page')).toBeInTheDocument();
    expect(api.purchaseTicket).not.toHaveBeenCalled();
  });

  it('checkout_approvedPurchaseShowsSuccessAndLinkToMyTickets', async () => {
    signIn();
    vi.mocked(api.purchaseTicket).mockResolvedValue({
      purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 201,
    });
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-completed')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'View My Tickets' })).toBeInTheDocument();
    expect(api.purchaseTicket).toHaveBeenCalledTimes(1);
    expect(vi.mocked(api.purchaseTicket).mock.calls[0][0]).toBe('jwt-for-component-tests');
  });

  it('checkout_202KeepsSameKeyForPendingRetry', async () => {
    signIn();
    vi.mocked(api.purchaseTicket)
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'PAYMENT_UNKNOWN', ticketId: null, ticketState: null, amount: '1.50', currency: 'EUR', httpStatus: 202 })
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 200 });
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-pending')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry same purchase' }));
    await waitFor(() => expect(api.purchaseTicket).toHaveBeenCalledTimes(2));
    const first = vi.mocked(api.purchaseTicket).mock.calls[0][1].idempotencyKey;
    const second = vi.mocked(api.purchaseTicket).mock.calls[1][1].idempotencyKey;
    expect(first).toBeTruthy();
    expect(second).toBe(first);
    expect(await screen.findByTestId('purchase-completed')).toBeInTheDocument();
  });

  it('checkout_networkFailureKeepsSameKeyAndDoesNotClaimRejection', async () => {
    signIn();
    vi.mocked(api.purchaseTicket)
      .mockRejectedValueOnce(new api.TicketingApiError('NETWORK_ERROR', 'Connection failed', 0))
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 200 });
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-failure')).toHaveTextContent('payment outcome is unknown');
    fireEvent.click(screen.getByRole('button', { name: 'Retry same purchase' }));
    await waitFor(() => expect(api.purchaseTicket).toHaveBeenCalledTimes(2));
    expect(vi.mocked(api.purchaseTicket).mock.calls[0][1].idempotencyKey)
      .toBe(vi.mocked(api.purchaseTicket).mock.calls[1][1].idempotencyKey);
  });

  it('checkout_typeUnavailableAfterClaim_reloadsAndRetriesAtOriginalFare', async () => {
    signIn();
    vi.mocked(api.purchaseTicket)
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'PAYMENT_UNKNOWN', ticketId: null, ticketState: null, amount: '1.50', currency: 'EUR', httpStatus: 202 })
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 200 });
    const checkout = renderPage(`/tickets/checkout/${ticketTypeId}`);
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-pending')).toBeInTheDocument();
    checkout.unmount();

    vi.mocked(api.getTicketCatalogue).mockResolvedValue([]);
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    expect(await screen.findByText('This ticket type is not available.')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Confirm purchase' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Retry same purchase' }));
    expect(await screen.findByTestId('purchase-completed')).toBeInTheDocument();
    expect(screen.getByText('€1.50')).toBeInTheDocument();
    expect(vi.mocked(api.purchaseTicket).mock.calls[1][1]).toEqual(vi.mocked(api.purchaseTicket).mock.calls[0][1]);
  });

  it('checkout_purchaseAmountDiffersFromDisplayedFare_showsRecordedPurchaseAmount', async () => {
    signIn();
    vi.mocked(api.getTicketCatalogue).mockResolvedValue([{ ...type, price: '1.75' }]);
    vi.mocked(api.purchaseTicket).mockResolvedValue({
      purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 200,
    });
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    expect(await screen.findByText('€1.75')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-completed')).toBeInTheDocument();
    expect(screen.getByText('€1.50')).toBeInTheDocument();
  });

  it('checkout_rejectedPaymentShowsFailureAndExplicitNewOperation', async () => {
    signIn();
    vi.mocked(api.purchaseTicket)
      .mockRejectedValueOnce(new api.TicketingApiError('PAYMENT_REJECTED', 'Payment was rejected', 422))
      .mockResolvedValueOnce({ purchaseId, purchaseStatus: 'COMPLETED', ticketId, ticketState: 'COMPRADO', amount: '1.50', currency: 'EUR', httpStatus: 201 });
    renderPage(`/tickets/checkout/${ticketTypeId}`);
    fireEvent.click(await screen.findByRole('button', { name: 'Confirm purchase' }));
    expect(await screen.findByTestId('purchase-failure')).toHaveTextContent('Payment was rejected');
    expect(api.purchaseTicket).toHaveBeenCalledTimes(1);
    fireEvent.click(screen.getByRole('button', { name: 'Start a new purchase' }));
    fireEvent.click(screen.getByRole('button', { name: 'Confirm purchase' }));
    await waitFor(() => expect(api.purchaseTicket).toHaveBeenCalledTimes(2));
    expect(vi.mocked(api.purchaseTicket).mock.calls[0][1].idempotencyKey)
      .not.toBe(vi.mocked(api.purchaseTicket).mock.calls[1][1].idempotencyKey);
  });

  it('myTickets_showsServerOwnedTicketStateAndValidity', async () => {
    signIn();
    vi.mocked(api.getMyTickets).mockResolvedValue([{ ticketId, ticketTypeId, ticketTypeName: 'Single Journey',
      state: 'COMPRADO', remainingJourneys: 1, firstValidatedAt: null, expiresAt: null,
    }]);
    renderPage('/tickets');
    expect(await screen.findByText('Single Journey')).toBeInTheDocument();
    expect(screen.getByText('Purchased')).toBeInTheDocument();
    expect(screen.getByText('Remaining journeys: 1')).toBeInTheDocument();
    expect(api.getMyTickets).toHaveBeenCalledWith('jwt-for-component-tests');
  });

  it('myTickets_emptyDisplaysNavigationBackToCatalogue', async () => {
    signIn();
    renderPage('/tickets');
    expect(await screen.findByText("You don't have any tickets yet.")).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Browse ticket catalogue' })).toHaveAttribute('href', '/tickets/catalogue');
  });
});
