import React from 'react';
import { useAuthStore } from '../useAuthStore';
import { NotFound } from '../../../pages/NotFound';

/**
 * Protects staff-only routes in the shared web app (RF-017, AS-02).
 * Renders a generic 404 Not Found page for unauthenticated or non-staff users
 * so restricted route existence is not disclosed.
 */
export function RequireStaff({ children }: { children: React.ReactElement }) {
  const isAuthenticated = useAuthStore((state) => state.isAuthenticated);
  const user = useAuthStore((state) => state.user);

  if (!isAuthenticated || !user || user.role !== 'staff') {
    return <NotFound />;
  }

  return children;
}
