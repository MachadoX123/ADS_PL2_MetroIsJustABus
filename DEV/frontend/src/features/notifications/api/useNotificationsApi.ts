import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '../../auth/useAuthStore';
import {
  listSubscriptions,
  createSubscription,
  cancelSubscription,
  getPreferences,
  updatePreferences,
  listNotifications,
  markNotificationRead,
} from './notificationsApi';
import type { CreateSubscriptionRequest, UpdatePreferencesRequest } from '../../../types/notifications';

// Query keys are scoped by user ID so one account never sees another's cached data.
// Hooks are only enabled for passenger-role users: the notifications backend
// enforces hasRole('PASSENGER') and returns 403 for staff (RNF-009).
function useUserId(): string {
  return useAuthStore((s) => s.user?.id) ?? 'anonymous';
}

function useIsPassenger(): boolean {
  return useAuthStore((s) => s.user?.role === 'passenger');
}

export function useSubscriptions() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  return useQuery({
    queryKey: ['subscriptions', userId],
    queryFn: () => listSubscriptions(token!),
    enabled: !!token && isPassenger,
  });
}

export function useCreateSubscription() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (req: CreateSubscriptionRequest) => createSubscription(token!, req),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['subscriptions', userId] }),
  });
}

export function useCancelSubscription() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => cancelSubscription(token!, id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['subscriptions', userId] }),
  });
}

export function usePreferences() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  return useQuery({
    queryKey: ['notification-preferences', userId],
    queryFn: () => getPreferences(token!),
    enabled: !!token && isPassenger,
  });
}

export function useUpdatePreferences() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (req: UpdatePreferencesRequest) => updatePreferences(token!, req),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notification-preferences', userId] }),
  });
}

export function useNotifications(unreadOnly = false) {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  return useQuery({
    queryKey: ['notifications', userId, unreadOnly],
    queryFn: () => listNotifications(token!, unreadOnly),
    enabled: !!token && isPassenger,
  });
}

export function useMarkNotificationRead() {
  const token = useAuthStore((s) => s.token);
  const userId = useUserId();
  const isPassenger = useIsPassenger();
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => markNotificationRead(token!, id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['notifications', userId] });
    },
  });
}
