import { ApiErrorResponseSchema } from '../../../types/auth';
import type {
  Subscription,
  CreateSubscriptionRequest,
  NotificationPreferences,
  UpdatePreferencesRequest,
  Notification,
} from '../../../types/notifications';

export class NotificationsApiError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.name = 'NotificationsApiError';
    this.code = code;
    this.status = status;
  }
}

function authHeaders(token: string): HeadersInit {
  return {
    'Content-Type': 'application/json',
    Accept: 'application/json',
    Authorization: `Bearer ${token}`,
  };
}

async function handleResponse<T>(response: Response): Promise<T> {
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    const parsed = ApiErrorResponseSchema.safeParse(data);
    if (parsed.success) {
      throw new NotificationsApiError(parsed.data.error.code, parsed.data.error.message, response.status);
    }
    throw new NotificationsApiError('UNKNOWN_ERROR', response.statusText, response.status);
  }
  return data as T;
}

// Subscriptions
export async function listSubscriptions(token: string): Promise<Subscription[]> {
  const res = await fetch('/api/v1/subscriptions', { headers: authHeaders(token) });
  return handleResponse<Subscription[]>(res);
}

export async function createSubscription(
  token: string,
  request: CreateSubscriptionRequest
): Promise<Subscription> {
  const res = await fetch('/api/v1/subscriptions', {
    method: 'POST',
    headers: authHeaders(token),
    body: JSON.stringify(request),
  });
  return handleResponse<Subscription>(res);
}

export async function cancelSubscription(token: string, id: string): Promise<void> {
  const res = await fetch(`/api/v1/subscriptions/${id}`, {
    method: 'DELETE',
    headers: authHeaders(token),
  });
  if (!res.ok && res.status !== 204) {
    const data = await res.json().catch(() => null);
    const parsed = ApiErrorResponseSchema.safeParse(data);
    if (parsed.success) {
      throw new NotificationsApiError(parsed.data.error.code, parsed.data.error.message, res.status);
    }
    throw new NotificationsApiError('UNKNOWN_ERROR', res.statusText, res.status);
  }
}

// Preferences
export async function getPreferences(token: string): Promise<NotificationPreferences> {
  const res = await fetch('/api/v1/notifications/preferences', { headers: authHeaders(token) });
  return handleResponse<NotificationPreferences>(res);
}

export async function updatePreferences(
  token: string,
  request: UpdatePreferencesRequest
): Promise<NotificationPreferences> {
  const res = await fetch('/api/v1/notifications/preferences', {
    method: 'PUT',
    headers: authHeaders(token),
    body: JSON.stringify(request),
  });
  return handleResponse<NotificationPreferences>(res);
}

// Inbox
export async function listNotifications(token: string, unreadOnly = false): Promise<Notification[]> {
  const res = await fetch(`/api/v1/notifications${unreadOnly ? '?unread=true' : ''}`, {
    headers: authHeaders(token),
  });
  return handleResponse<Notification[]>(res);
}

export async function markNotificationRead(token: string, id: string): Promise<Notification> {
  const res = await fetch(`/api/v1/notifications/${id}/read`, {
    method: 'POST',
    headers: authHeaders(token),
  });
  return handleResponse<Notification>(res);
}
