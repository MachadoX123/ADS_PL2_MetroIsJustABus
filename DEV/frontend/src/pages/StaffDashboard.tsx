import React from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '../features/auth/useAuthStore';
import { getStaffOverview, StaffApiError } from '../features/staff/staffApi';
import { Alert, AlertDescription } from '../components/ui/alert';

interface SectionMeta {
  title: string;
  description: string;
  to?: string;
  actionLabel?: string;
}

const SECTION_LABELS: Record<string, SectionMeta> = {
  disruptions: {
    title: 'Disruptions',
    description: 'Register, update, and resolve delays, cancellations, or diversions.',
    to: '/staff/disruptions',
    actionLabel: 'Manage disruptions →',
  },
  'network-and-schedules': {
    title: 'Network & Schedules',
    description: 'Manage transit lines, stops, schedules, and planned trips.',
    to: '/staff/network',
    actionLabel: 'Manage network →',
  },
  'trip-capacity': {
    title: 'Trip Capacity & Occupancy',
    description: 'Configure planned trip capacity and monitor passenger occupancy.',
    to: '/lines',
    actionLabel: 'Choose a line →',
  },
  'ticket-catalogue': {
    title: 'Ticket Catalogue',
    description: 'Manage available ticket types and fixed fares.',
    to: '/staff/ticket-catalogue',
    actionLabel: 'Manage ticket catalogue →',
  },
  'validation-activity': {
    title: 'Validation Activity',
    description: 'View ticket usage and accepted validations.',
    to: '/staff/reports',
    actionLabel: 'Open validation report →',
  },
  'activity-history': {
    title: 'Activity History',
    description: 'Consult immutable disruption revisions and ticket validation records.',
    to: '/staff/history',
    actionLabel: 'View history →',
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

              if (info.to) {
                return (
                  <Link
                    key={key}
                    to={info.to}
                    className="block bg-white p-6 rounded-xl shadow-sm border border-gray-200 hover:border-blue-400 hover:shadow transition-all space-y-2"
                    data-testid={`staff-section-${key}`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <h2 className="text-lg font-semibold text-gray-900">{info.title}</h2>
                      <span className="text-xs font-medium text-blue-600">{info.actionLabel}</span>
                    </div>
                    <p className="text-sm text-gray-600">{info.description}</p>
                  </Link>
                );
              }

              return (
                <div
                  key={key}
                  className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 space-y-2 opacity-80"
                  data-testid={`staff-section-${key}`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <h2 className="text-lg font-semibold text-gray-900">{info.title}</h2>
                    <span className="text-xs font-medium text-gray-400">Coming soon</span>
                  </div>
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
