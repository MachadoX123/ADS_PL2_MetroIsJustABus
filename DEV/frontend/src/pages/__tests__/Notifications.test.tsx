import React from 'react';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Notifications } from '../Notifications';
import * as notifHooks from '../../features/notifications/api/useNotificationsApi';

vi.mock('../../features/notifications/api/useNotificationsApi');

const passengerId = '990e8400-e29b-41d4-a716-446655440000';
const notificationId = '770e8400-e29b-41d4-a716-446655440000';

const unreadNotification = {
  id: notificationId,
  eventId: '880e8400-e29b-41d4-a716-446655440000',
  eventType: 'DISRUPTION_CREATED',
  channel: 'IN_APP',
  title: 'New disruption',
  body: 'Red Line has a delay',
  readAt: null,
  createdAt: '2026-12-01T10:00:00Z',
};

const preferences = {
  passengerId,
  channels: ['IN_APP'],
  eventTypes: ['DISRUPTION_CREATED'],
};

const markReadMutate = vi.fn();
const updatePrefsMutate = vi.fn();

function mockHooks(notifications: unknown[] = [unreadNotification]) {
  vi.mocked(notifHooks.useNotifications).mockReturnValue({
    data: notifications, isLoading: false,
  } as never);
  vi.mocked(notifHooks.useMarkNotificationRead).mockReturnValue({
    mutate: markReadMutate,
  } as never);
  vi.mocked(notifHooks.usePreferences).mockReturnValue({ data: preferences } as never);
  vi.mocked(notifHooks.useUpdatePreferences).mockReturnValue({
    mutate: updatePrefsMutate,
  } as never);
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <Notifications />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Notifications page (RF-041, RF-046, task 7.3)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockHooks();
  });

  it('render_withUnreadNotification_displaysInboxEntryWithMarkReadButton', () => {
    renderPage();

    expect(screen.getByRole('heading', { name: 'Notifications' })).toBeInTheDocument();
    // "New disruption" appears both as a preference label and as the notification title
    expect(screen.getAllByText('New disruption').length).toBeGreaterThan(0);
    expect(screen.getByText('Red Line has a delay')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Mark read/i })).toBeInTheDocument();
  });

  it('click_markRead_callsMarkNotificationReadMutation', () => {
    renderPage();

    fireEvent.click(screen.getByRole('button', { name: /Mark read/i }));

    expect(markReadMutate).toHaveBeenCalledWith(notificationId);
  });

  it('toggle_emailChannel_callsUpdatePreferencesWithEmailAdded', () => {
    renderPage();

    fireEvent.click(screen.getByLabelText(/Email/i));

    expect(updatePrefsMutate).toHaveBeenCalledWith({
      channels: ['IN_APP', 'EMAIL'],
      eventTypes: ['DISRUPTION_CREATED'],
    });
  });

  it('toggle_unreadOnly_requestsUnreadNotifications', () => {
    renderPage();

    fireEvent.click(screen.getByLabelText(/Unread only/i));

    expect(vi.mocked(notifHooks.useNotifications)).toHaveBeenLastCalledWith(true);
  });

  it('render_emptyInbox_displaysEmptyMessage', () => {
    mockHooks([]);
    renderPage();

    expect(screen.getByText(/No notifications/i)).toBeInTheDocument();
  });
});
