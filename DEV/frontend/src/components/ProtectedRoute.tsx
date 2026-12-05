import React from 'react';
import { Navigate, Outlet } from 'react-router-dom';
import { useAuthStore } from '../features/auth/useAuthStore';

/**
 * Route guard that only allows staff users to access the wrapped routes (RF-017, RF-051).
 */
export function ProtectedRoute() {
  const { isAuthenticated, user } = useAuthStore();

  if (!isAuthenticated || user?.role !== 'staff') {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
}
