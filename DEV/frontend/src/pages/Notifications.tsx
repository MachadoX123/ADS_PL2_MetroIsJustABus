import { useState } from 'react';
import {
  useNotifications,
  useMarkNotificationRead,
  usePreferences,
  useUpdatePreferences,
} from '../features/notifications/api/useNotificationsApi';

const ALL_EVENT_TYPES = [
  'DISRUPTION_CREATED',
  'DISRUPTION_UPDATED',
  'DISRUPTION_RESOLVED',
  'SCHEDULE_CHANGED',
  'OCCUPANCY_ALERT',
] as const;

const EVENT_TYPE_LABELS: Record<string, string> = {
  DISRUPTION_CREATED: 'New disruption',
  DISRUPTION_UPDATED: 'Disruption update',
  DISRUPTION_RESOLVED: 'Disruption resolved',
  SCHEDULE_CHANGED: 'Schedule change',
  OCCUPANCY_ALERT: 'Occupancy alerts (high / full)',
};

const CHANNEL_LABELS: Record<string, string> = {
  EMAIL: 'Email',
};

export function Notifications() {
  const [unreadOnly, setUnreadOnly] = useState(false);
  const { data: notifications, isLoading } = useNotifications(unreadOnly);
  const markRead = useMarkNotificationRead();
  const { data: preferences } = usePreferences();
  const updatePrefs = useUpdatePreferences();

  const toggleChannel = (channel: string) => {
    if (!preferences) return;
    const channels = preferences.channels.includes(channel)
      ? preferences.channels.filter((c: string) => c !== channel)
      : [...preferences.channels, channel];
    updatePrefs.mutate({ channels, eventTypes: preferences.eventTypes });
  };

  const toggleEventType = (eventType: string) => {
    if (!preferences) return;
    const eventTypes = preferences.eventTypes.includes(eventType)
      ? preferences.eventTypes.filter((e: string) => e !== eventType)
      : [...preferences.eventTypes, eventType];
    updatePrefs.mutate({ channels: preferences.channels, eventTypes });
  };

  return (
    <div className="max-w-3xl mx-auto p-6">
      <h1 className="text-2xl font-bold mb-6">Notifications</h1>

      {preferences && (
        <div className="bg-white p-4 rounded-lg shadow mb-6">
          <h2 className="font-semibold mb-3">Notification Preferences</h2>
          <div className="mb-3">
            <span className="text-sm text-gray-600 mr-3">Delivery:</span>
            <span className="text-sm text-gray-500 mr-4">In-App (always on)</span>
            {Object.keys(CHANNEL_LABELS).map((ch) => (
              <label key={ch} className="mr-4 text-sm">
                <input
                  type="checkbox"
                  checked={preferences.channels.includes(ch)}
                  onChange={() => toggleChannel(ch)}
                  className="mr-1"
                />
                {CHANNEL_LABELS[ch]}
              </label>
            ))}
          </div>
          <div>
            <span className="text-sm text-gray-600 mr-3">Notify me about:</span>
            <div className="flex flex-wrap gap-x-4 gap-y-1 mt-1">
              {ALL_EVENT_TYPES.map((et) => (
                <label key={et} className="text-sm">
                  <input
                    type="checkbox"
                    checked={preferences.eventTypes.includes(et)}
                    onChange={() => toggleEventType(et)}
                    className="mr-1"
                  />
                  {EVENT_TYPE_LABELS[et] ?? et}
                </label>
              ))}
            </div>
          </div>
        </div>
      )}

      <div className="flex justify-between items-center mb-4">
        <h2 className="font-semibold">Inbox</h2>
        <label className="text-sm text-gray-600">
          <input
            type="checkbox"
            checked={unreadOnly}
            onChange={(e) => setUnreadOnly(e.target.checked)}
            className="mr-1"
          />
          Unread only
        </label>
      </div>

      {isLoading ? (
        <p className="text-gray-500">Loading...</p>
      ) : notifications && notifications.length === 0 ? (
        <p className="text-gray-500">No notifications.</p>
      ) : (
        <ul className="space-y-2">
          {notifications?.map((n) => (
            <li
              key={n.id}
              className={`p-4 rounded-lg shadow ${n.readAt ? 'bg-white' : 'bg-blue-50 border-l-4 border-blue-500'}`}
            >
              <div className="flex justify-between">
                <span className="font-medium">{n.title}</span>
                {!n.readAt && (
                  <button
                    onClick={() => markRead.mutate(n.id)}
                    className="text-blue-600 text-sm hover:underline"
                  >
                    Mark read
                  </button>
                )}
              </div>
              <p className="text-gray-600 text-sm mt-1">{n.body}</p>
              <p className="text-gray-400 text-xs mt-1">{new Date(n.createdAt).toLocaleString()}</p>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
