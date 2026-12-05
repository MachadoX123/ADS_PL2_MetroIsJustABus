import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuthStore } from '../useAuthStore';

/**
 * Protects general authenticated routes such as /dashboard.
 */
export function RequireAuth({ children }: { children: React.ReactElement }) {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const user = useAuthStore((state) => state.user);
  const location = useLocation();

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  return children;
}
