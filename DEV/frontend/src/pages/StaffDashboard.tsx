import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '../features/auth/useAuthStore';
import { getStaffOverview, StaffApiError } from '../features/staff/staffApi';
import { Alert, AlertDescription } from '../components/ui/alert';

const SECTION_LABELS: Record<string, { title: string; description: string }> = {
  'network-and-schedules': {
    title: 'Network & Schedules',
    description: 'Manage transit lines, stops, schedules, and planned trips.',
  },
  disruptions: {
    title: 'Disruptions',
    description: 'Register, update, and resolve delays, cancellations, or diversions.',
  },
  'trip-capacity': {
    title: 'Trip Capacity & Occupancy',
    description: 'Configure planned trip capacity and monitor passenger occupancy.',
  },
  'ticket-catalogue': {
    title: 'Ticket Catalogue',
    description: 'Manage available ticket types and fixed fares.',
  },
};

export function StaffDashboard() {
  const token = useAuthStore((state) => state.token);
  const user = useAuthStore((state) => state.user);

  const overviewQuery = useQuery({
    queryKey: ['staff', 'overview'],
    queryFn: () => getStaffOverview(token || ''),
    enabled: Boolean(token),
  });

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-10 sm:px-6 lg:px-8" data-testid="staff-dashboard">
      <div className="max-w-5xl mx-auto space-y-6">
        <div className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">Staff Operations Workspace</h1>
            <p className="text-sm text-gray-600 mt-1">
              Signed in as <strong className="font-semibold">{overviewQuery.data?.name || user?.name || user?.email}</strong>
            </p>
          </div>
          <span className="inline-flex items-center px-3 py-1 rounded-full text-xs font-medium bg-blue-100 text-blue-800 uppercase">
            {overviewQuery.data?.role || user?.role}
          </span>
        </div>

        {overviewQuery.isPending && (
          <p role="status" className="text-sm text-gray-600">Loading operational workspace...</p>
        )}

        {overviewQuery.isError && (
          <Alert variant="destructive">
            <AlertDescription>
              {overviewQuery.error instanceof StaffApiError
                ? overviewQuery.error.message
                : 'Unable to verify staff workspace permissions.'}
            </AlertDescription>
          </Alert>
        )}

        {overviewQuery.isSuccess && (
          <div className="grid gap-4 sm:grid-cols-2">
            {overviewQuery.data.sections.map((key) => {
              const info = SECTION_LABELS[key] ?? {
                title: key,
                description: 'Operational management module.',
              };
              return (
                <div
                  key={key}
                  className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 space-y-2"
                  data-testid={`staff-section-${key}`}
                >
                  <h2 className="text-lg font-semibold text-gray-900">{info.title}</h2>
                  <p className="text-sm text-gray-600">{info.description}</p>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
