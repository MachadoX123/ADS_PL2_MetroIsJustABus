import React from 'react';
import { Link } from 'react-router-dom';
import { useAuthStore } from '../features/auth/useAuthStore';
import { useNotifications } from '../features/notifications/api/useNotificationsApi';
import { StaffDashboard } from './StaffDashboard';

/**
 * Role-aware dashboard at /dashboard (RF-017, AS-02).
 * Renders the Staff Operations Workspace for staff users and the Passenger Dashboard for passengers.
 * The passenger dashboard shows an unread notification summary (RF-046).
 */
export function Dashboard() {
  const user = useAuthStore((state) => state.user);
  const { data: unreadNotifications } = useNotifications(true);
  const unreadCount = unreadNotifications?.length ?? 0;
  const latestNotification = unreadNotifications?.[0];

  if (user?.role === 'staff') {
    return <StaffDashboard />;
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4" data-testid="passenger-dashboard">
      <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center max-w-md w-full space-y-4">
        <h1 className="text-2xl font-bold text-gray-900">Passenger Dashboard</h1>
        <p className="text-gray-600">Welcome to MetroIsJustABus</p>

        <Link
          to="/notifications"
          className="block bg-gray-50 hover:bg-gray-100 rounded-lg p-4 border border-gray-200 transition-colors"
          data-testid="dashboard-notifications-card"
        >
          <div className="flex items-center justify-between">
            <span className="font-medium text-gray-800">Notifications</span>
            {unreadCount > 0 ? (
              <span
                className="inline-flex items-center justify-center min-w-[1.5rem] h-6 px-1.5 rounded-full bg-red-600 text-white text-sm font-semibold"
                data-testid="dashboard-unread-badge"
              >
                {unreadCount > 99 ? '99+' : unreadCount} unread
              </span>
            ) : (
              <span className="text-sm text-gray-400">All caught up</span>
            )}
          </div>
          {latestNotification && (
            <p className="text-sm text-gray-500 mt-1 text-left truncate">
              Latest: {latestNotification.title}
            </p>
          )}
        </Link>
      </div>
    </div>
  );
}
