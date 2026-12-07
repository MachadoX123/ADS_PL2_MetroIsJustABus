import React from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '../features/auth/useAuthStore';
import { logoutUser } from '../features/auth/authApi';
import { useNotifications } from '../features/notifications/api/useNotificationsApi';
import { Button } from './ui/button';

export function Navbar() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { isAuthenticated, user, token, logout } = useAuthStore();
  const { data: unreadNotifications } = useNotifications(true);
  const unreadCount = unreadNotifications?.length ?? 0;

  const handleLogout = async () => {
    try {
      await logoutUser(token);
    } finally {
      logout();
      queryClient.clear();
      navigate('/login');
    }
  };

  return (
    <header className="bg-white border-b border-gray-200">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
        <div className="flex items-center space-x-6">
          <Link to="/" className="text-xl font-bold tracking-tight text-gray-900">
            MetroIsJustABus
          </Link>
          <nav className="flex space-x-4 text-sm font-medium text-gray-600">
            <Link to="/lines" className="hover:text-gray-900">
              Timetables &amp; Lines
            </Link>
            <Link to="/stops" className="hover:text-gray-900">
              Fake Metro Stops
            </Link>
            <Link to="/tickets/catalogue" className="hover:text-gray-900">
              Ticket Catalogue
            </Link>
            {isAuthenticated && user?.role === 'passenger' && (
              <Link to="/tickets" className="hover:text-gray-900">
                My Tickets
              </Link>
            )}
            {isAuthenticated && user?.role === 'passenger' && (
              <Link to="/subscriptions" className="hover:text-gray-900" data-testid="nav-subscriptions-link">
                Subscriptions
              </Link>
            )}
            {isAuthenticated && user?.role === 'passenger' && (
              <Link to="/notifications" className="hover:text-gray-900 relative" data-testid="nav-notifications-link">
                Notifications
                {unreadCount > 0 && (
                  <span
                    className="absolute -top-2 -right-3 inline-flex items-center justify-center min-w-[1.25rem] h-5 px-1 rounded-full bg-red-600 text-white text-xs font-semibold"
                    data-testid="nav-notifications-badge"
                  >
                    {unreadCount > 99 ? '99+' : unreadCount}
                  </span>
                )}
              </Link>
            )}
            {isAuthenticated && (
              <Link to="/dashboard" className="hover:text-gray-900" data-testid="nav-dashboard-link">
                Dashboard
              </Link>
            )}
          </nav>
        </div>

        <div className="flex items-center space-x-4">
          {isAuthenticated && user ? (
            <div className="flex items-center space-x-3">
              <span className="text-sm text-gray-700" data-testid="user-greeting">
                Signed in as <strong className="font-semibold">{user.name || user.email}</strong>
              </span>
              {user.role === 'staff' && (
                <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-blue-100 text-blue-800 capitalize" data-testid="user-role-badge">
                  {user.role}
                </span>
              )}
              <Button
                variant="outline"
                size="sm"
                onClick={handleLogout}
                data-testid="logout-button"
              >
                Sign out
              </Button>
            </div>
          ) : (
            <div className="flex items-center space-x-2">
              <Link to="/login">
                <Button variant="ghost" size="sm" data-testid="nav-login-link">
                  Sign in
                </Button>
              </Link>
              <Link to="/register">
                <Button size="sm" data-testid="nav-register-link">
                  Create account
                </Button>
              </Link>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
