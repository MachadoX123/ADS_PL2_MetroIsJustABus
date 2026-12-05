import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '../auth/useAuthStore';
import {
  getMyTickets, getTicketCatalogue, purchaseTicket,
  TicketingApiError, type PurchaseVariables,
} from './ticketingApi';

export const ticketCatalogueKey = ['ticketing', 'catalogue'] as const;

export function useTicketCatalogue() {
  return useQuery({ queryKey: ticketCatalogueKey, queryFn: getTicketCatalogue, refetchOnWindowFocus: true });
}

export function useMyTickets() {
  const token = useAuthStore((state) => state.token);
  const userId = useAuthStore((state) => state.user?.id);
  return useQuery({
    queryKey: ['ticketing', 'my-tickets', userId],
    queryFn: () => getMyTickets(token!),
    enabled: Boolean(token && userId),
    retry: false,
  });
}

export function usePurchaseTicket() {
  const token = useAuthStore((state) => state.token);
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (variables: PurchaseVariables) => {
      if (!token) {
        return Promise.reject(new TicketingApiError('UNAUTHORIZED', 'Sign in to purchase a ticket.', 401));
      }
      return purchaseTicket(token, variables);
    },
    retry: false, // No automatic resubmission of purchases; the UI owns the stable key.
    onSuccess: (result) => {
      if (result.httpStatus !== 202 && result.ticketId) {
        void queryClient.invalidateQueries({ queryKey: ['ticketing', 'my-tickets'] });
      }
    },
  });
}
