import React from 'react';
import { useAuthStore } from '../features/auth/useAuthStore';
import { StaffDashboard } from './StaffDashboard';

/**
 * Role-aware dashboard at /dashboard (RF-017, AS-02).
 * Renders the Staff Operations Workspace for staff users and the Passenger Dashboard for passengers.
 */
export function Dashboard() {
  const user = useAuthStore((state) => state.user);

  if (user?.role === 'staff') {
    return <StaffDashboard />;
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4" data-testid="passenger-dashboard">
      <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center max-w-md w-full">
        <h1 className="text-2xl font-bold text-gray-900">Passenger Dashboard</h1>
        <p className="text-gray-600 mt-2">Welcome to MetroIsJustABus</p>
      </div>
    </div>
  );
}

