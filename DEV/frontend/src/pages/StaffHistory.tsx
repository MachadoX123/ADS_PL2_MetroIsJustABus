import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '../features/auth/useAuthStore';
import {
  getStaffDisruptionHistory,
  getStaffValidationHistory,
  StaffApiError,
} from '../features/staff/staffApi';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { Input } from '../components/ui/input';
import { Label } from '../components/ui/label';
import type {
  DisruptionHistoryEntry,
  DisruptionHistoryEventType,
  DisruptionStatus,
  DisruptionType,
} from '../types/disruption';

type HistoryTab = 'disruptions' | 'validations';

const EVENT_TYPE_STYLES: Record<DisruptionHistoryEventType, string> = {
  CREATED: 'bg-blue-100 text-blue-800',
  UPDATED: 'bg-amber-100 text-amber-800',
  RESOLVED: 'bg-green-100 text-green-800',
  BASELINE: 'bg-gray-100 text-gray-700',
};

const DISRUPTION_TYPE_STYLES: Record<DisruptionType, string> = {
  DELAY: 'bg-amber-100 text-amber-800',
  CANCELLATION: 'bg-red-100 text-red-800',
  DIVERSION: 'bg-blue-100 text-blue-800',
  OTHER: 'bg-gray-100 text-gray-800',
};

const DISRUPTION_STATUS_STYLES: Record<DisruptionStatus, string> = {
  ACTIVE: 'bg-red-100 text-red-800',
  RESOLVED: 'bg-gray-100 text-gray-600',
};

const EVENT_FILTER_OPTIONS: Array<{ label: string; value: DisruptionHistoryEventType | undefined }> = [
  { label: 'All Events', value: undefined },
  { label: 'Created', value: 'CREATED' },
  { label: 'Updated', value: 'UPDATED' },
  { label: 'Resolved', value: 'RESOLVED' },
  { label: 'Baseline', value: 'BASELINE' },
];

function formatDisruptionTarget(entry: DisruptionHistoryEntry): string {
  switch (entry.scopeType) {
    case 'LINE':
      return entry.lineName ?? entry.lineId ?? '—';
    case 'STOPS':
      return entry.stopIds && entry.stopIds.length > 0
        ? `${entry.stopIds.length} stop${entry.stopIds.length === 1 ? '' : 's'}`
        : '—';
    case 'TRIPS':
      return entry.plannedTripLabel ?? entry.plannedTripId ?? '—';
    case 'PERIOD':
      return 'Time period';
    default:
      return '—';
  }
}

function shortUuid(id: string): string {
  return id.length > 8 ? `${id.slice(0, 8)}…` : id;
}

export function StaffHistory() {
  const token = useAuthStore((state) => state.token);
  const [activeTab, setActiveTab] = useState<HistoryTab>('disruptions');
  const [eventTypeFilter, setEventTypeFilter] = useState<DisruptionHistoryEventType | undefined>(undefined);
  const [serviceDateFilter, setServiceDateFilter] = useState<string>('');

  const disruptionHistoryQuery = useQuery({
    queryKey: ['staff', 'history', 'disruptions', eventTypeFilter ?? 'all'],
    queryFn: () =>
      getStaffDisruptionHistory(token || '', {
        eventType: eventTypeFilter,
        limit: 100,
      }),
    enabled: Boolean(token) && activeTab === 'disruptions',
  });

  const validationHistoryQuery = useQuery({
    queryKey: ['staff', 'history', 'validations', serviceDateFilter || 'all'],
    queryFn: () =>
      getStaffValidationHistory(token || '', {
        serviceDate: serviceDateFilter || undefined,
        limit: 100,
      }),
    enabled: Boolean(token) && activeTab === 'validations',
  });

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-8 sm:px-6 lg:px-8" data-testid="staff-history-page">
      <div className="max-w-7xl mx-auto space-y-6">
        <div className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">Activity History</h1>
            <p className="text-sm text-gray-600 mt-1">
              Consult immutable disruption revisions and recorded ticket validation activity.
            </p>
          </div>
          <Link to="/staff">
            <Button variant="outline" size="sm">Back to workspace</Button>
          </Link>
        </div>

        <div className="flex flex-wrap items-center gap-2" role="tablist" aria-label="Activity history categories">
          <Button
            type="button"
            role="tab"
            aria-selected={activeTab === 'disruptions'}
            variant={activeTab === 'disruptions' ? 'default' : 'outline'}
            size="sm"
            onClick={() => setActiveTab('disruptions')}
            data-testid="history-tab-disruptions"
          >
            Disruptions History
          </Button>
          <Button
            type="button"
            role="tab"
            aria-selected={activeTab === 'validations'}
            variant={activeTab === 'validations' ? 'default' : 'outline'}
            size="sm"
            onClick={() => setActiveTab('validations')}
            data-testid="history-tab-validations"
          >
            Ticket Validations
          </Button>
        </div>

        {activeTab === 'disruptions' && (
          <section className="space-y-4" aria-label="Disruptions history">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap gap-2">
                {EVENT_FILTER_OPTIONS.map((option) => (
                  <Button
                    key={option.label}
                    type="button"
                    size="sm"
                    variant={eventTypeFilter === option.value ? 'default' : 'outline'}
                    onClick={() => setEventTypeFilter(option.value)}
                    data-testid={`disruption-event-filter-${option.value ?? 'ALL'}`}
                  >
                    {option.label}
                  </Button>
                ))}
              </div>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => disruptionHistoryQuery.refetch()}
                disabled={disruptionHistoryQuery.isFetching}
              >
                {disruptionHistoryQuery.isFetching ? 'Refreshing...' : 'Refresh'}
              </Button>
            </div>

            {disruptionHistoryQuery.isPending && (
              <p role="status" className="text-sm text-gray-600">Loading disruption history...</p>
            )}

            {disruptionHistoryQuery.isError && (
              <Alert variant="destructive">
                <AlertDescription>
                  {disruptionHistoryQuery.error instanceof StaffApiError
                    ? disruptionHistoryQuery.error.message
                    : 'Unable to load disruption history.'}
                </AlertDescription>
              </Alert>
            )}

            {disruptionHistoryQuery.isSuccess && (
              <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-x-auto">
                <table className="w-full" data-testid="disruption-history-table">
                  <thead className="bg-gray-50 text-left text-xs font-semibold text-gray-500 uppercase">
                    <tr>
                      <th className="px-4 py-3">Changed At</th>
                      <th className="px-4 py-3">Event</th>
                      <th className="px-4 py-3">Version</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Message</th>
                      <th className="px-4 py-3">Target</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-4 py-3">Details</th>
                    </tr>
                  </thead>
                  <tbody>
                    {disruptionHistoryQuery.data.map((entry) => {
                      const target = formatDisruptionTarget(entry);
                      return (
                        <tr
                          key={entry.id}
                          className="border-b border-gray-200 hover:bg-gray-50"
                          data-testid="disruption-history-row"
                        >
                          <td className="px-4 py-3 text-sm text-gray-500 whitespace-nowrap">
                            {new Date(entry.changedAt).toLocaleString()}
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap">
                            <span
                              className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${EVENT_TYPE_STYLES[entry.eventType]}`}
                            >
                              {entry.eventType}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-sm font-medium text-gray-700 whitespace-nowrap">
                            v{entry.version}
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap">
                            <span
                              className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${DISRUPTION_TYPE_STYLES[entry.type]}`}
                            >
                              {entry.type}
                            </span>
                          </td>
                          <td className="px-4 py-3 text-sm text-gray-900 max-w-xs truncate" title={entry.message}>
                            {entry.message}
                          </td>
                          <td className="px-4 py-3 text-sm text-gray-600 max-w-xs truncate" title={target}>
                            {target}
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap">
                            <span
                              className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${DISRUPTION_STATUS_STYLES[entry.status]}`}
                            >
                              {entry.status}
                            </span>
                          </td>
                          <td className="px-4 py-3 whitespace-nowrap">
                            <Link
                              to={`/staff/disruptions/${entry.disruptionId}`}
                              className="text-sm font-medium text-blue-600 hover:underline"
                            >
                              View
                            </Link>
                          </td>
                        </tr>
                      );
                    })}
                    {disruptionHistoryQuery.data.length === 0 && (
                      <tr>
                        <td colSpan={8} className="px-4 py-8 text-center text-sm text-gray-500">
                          No disruption history entries found.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}

        {activeTab === 'validations' && (
          <section className="space-y-4" aria-label="Ticket validation history">
            <div className="bg-white p-4 rounded-xl shadow-sm border border-gray-200 flex flex-wrap items-end justify-between gap-4">
              <div className="flex flex-wrap items-end gap-3">
                <div className="space-y-1">
                  <Label htmlFor="validation-service-date">Service Date</Label>
                  <Input
                    id="validation-service-date"
                    type="date"
                    value={serviceDateFilter}
                    onChange={(e) => setServiceDateFilter(e.target.value)}
                    className="w-48"
                    data-testid="validation-service-date-input"
                  />
                </div>
                {serviceDateFilter && (
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => setServiceDateFilter('')}
                    data-testid="validation-clear-date-button"
                  >
                    Clear date
                  </Button>
                )}
              </div>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => validationHistoryQuery.refetch()}
                disabled={validationHistoryQuery.isFetching}
              >
                {validationHistoryQuery.isFetching ? 'Refreshing...' : 'Refresh'}
              </Button>
            </div>

            {validationHistoryQuery.isPending && (
              <p role="status" className="text-sm text-gray-600">Loading validation history...</p>
            )}

            {validationHistoryQuery.isError && (
              <Alert variant="destructive">
                <AlertDescription>
                  {validationHistoryQuery.error instanceof StaffApiError
                    ? validationHistoryQuery.error.message
                    : 'Unable to load validation history.'}
                </AlertDescription>
              </Alert>
            )}

            {validationHistoryQuery.isSuccess && (
              <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-x-auto">
                <table className="w-full" data-testid="validation-history-table">
                  <thead className="bg-gray-50 text-left text-xs font-semibold text-gray-500 uppercase">
                    <tr>
                      <th className="px-4 py-3">Validated At</th>
                      <th className="px-4 py-3">Outcome</th>
                      <th className="px-4 py-3">Ticket Type</th>
                      <th className="px-4 py-3">Service Date</th>
                      <th className="px-4 py-3">Ticket ID</th>
                      <th className="px-4 py-3">Planned Trip / Occurrence</th>
                    </tr>
                  </thead>
                  <tbody>
                    {validationHistoryQuery.data.map((item) => (
                      <tr
                        key={item.validationId}
                        className="border-b border-gray-200 hover:bg-gray-50"
                        data-testid="validation-history-row"
                      >
                        <td className="px-4 py-3 text-sm text-gray-500 whitespace-nowrap">
                          {new Date(item.validatedAt).toLocaleString()}
                        </td>
                        <td className="px-4 py-3 whitespace-nowrap">
                          <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-medium bg-green-100 text-green-800">
                            {item.outcome}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-sm text-gray-900">
                          <div className="font-medium">{item.ticketTypeName ?? '—'}</div>
                          {item.ticketTypeCode && (
                            <div className="text-xs text-gray-500">{item.ticketTypeCode}</div>
                          )}
                        </td>
                        <td className="px-4 py-3 text-sm text-gray-700 whitespace-nowrap">
                          {item.serviceDate}
                        </td>
                        <td className="px-4 py-3 whitespace-nowrap">
                          <code className="text-xs text-gray-600" title={item.ticketId}>
                            {shortUuid(item.ticketId)}
                          </code>
                        </td>
                        <td className="px-4 py-3 whitespace-nowrap">
                          <div className="space-y-0.5">
                            <div>
                              <span className="text-xs text-gray-400 mr-1">Trip:</span>
                              <code className="text-xs text-gray-600" title={item.plannedTripId}>
                                {shortUuid(item.plannedTripId)}
                              </code>
                            </div>
                            <div>
                              <span className="text-xs text-gray-400 mr-1">Occ:</span>
                              <code className="text-xs text-gray-600" title={item.occurrenceId}>
                                {shortUuid(item.occurrenceId)}
                              </code>
                            </div>
                          </div>
                        </td>
                      </tr>
                    ))}
                    {validationHistoryQuery.data.length === 0 && (
                      <tr>
                        <td colSpan={6} className="px-4 py-8 text-center text-sm text-gray-500">
                          No ticket validation records found.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}
      </div>
    </div>
  );
}
