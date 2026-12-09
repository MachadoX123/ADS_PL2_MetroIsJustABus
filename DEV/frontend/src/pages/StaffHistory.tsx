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

const HISTORY_LIMIT = 100;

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

function toIsoInstant(localDateTime: string): string | undefined {
  if (!localDateTime) return undefined;
  const parsed = new Date(localDateTime);
  if (Number.isNaN(parsed.getTime())) return undefined;
  return parsed.toISOString();
}

export function StaffHistory() {
  const token = useAuthStore((state) => state.token);
  const [activeTab, setActiveTab] = useState<HistoryTab>('disruptions');

  const [eventTypeFilter, setEventTypeFilter] = useState<DisruptionHistoryEventType | undefined>(undefined);
  const [disruptionFrom, setDisruptionFrom] = useState<string>('');
  const [disruptionTo, setDisruptionTo] = useState<string>('');

  const [serviceDateFilter, setServiceDateFilter] = useState<string>('');
  const [validationFrom, setValidationFrom] = useState<string>('');
  const [validationTo, setValidationTo] = useState<string>('');

  const disruptionFromIso = toIsoInstant(disruptionFrom);
  const disruptionToIso = toIsoInstant(disruptionTo);
  const isDisruptionRangeInvalid = Boolean(
    disruptionFromIso && disruptionToIso && disruptionFromIso > disruptionToIso
  );

  const validationFromIso = toIsoInstant(validationFrom);
  const validationToIso = toIsoInstant(validationTo);
  const isValidationRangeInvalid = Boolean(
    validationFromIso && validationToIso && validationFromIso > validationToIso
  );

  const disruptionHistoryQuery = useQuery({
    queryKey: [
      'staff',
      'history',
      'disruptions',
      eventTypeFilter ?? 'all',
      disruptionFromIso ?? '',
      disruptionToIso ?? '',
    ],
    queryFn: () =>
      getStaffDisruptionHistory(token || '', {
        eventType: eventTypeFilter,
        from: disruptionFromIso,
        to: disruptionToIso,
        limit: HISTORY_LIMIT,
      }),
    enabled: Boolean(token) && activeTab === 'disruptions' && !isDisruptionRangeInvalid,
  });

  const validationHistoryQuery = useQuery({
    queryKey: [
      'staff',
      'history',
      'validations',
      serviceDateFilter || 'all',
      validationFromIso ?? '',
      validationToIso ?? '',
    ],
    queryFn: () =>
      getStaffValidationHistory(token || '', {
        serviceDate: serviceDateFilter || undefined,
        from: validationFromIso,
        to: validationToIso,
        limit: HISTORY_LIMIT,
      }),
    enabled: Boolean(token) && activeTab === 'validations' && !isValidationRangeInvalid,
  });

  const hasDisruptionTimeFilters = Boolean(disruptionFrom || disruptionTo);
  const hasValidationFilters = Boolean(serviceDateFilter || validationFrom || validationTo);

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
            id="history-tab-disruptions"
            aria-selected={activeTab === 'disruptions'}
            aria-controls="history-panel-disruptions"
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
            id="history-tab-validations"
            aria-selected={activeTab === 'validations'}
            aria-controls="history-panel-validations"
            variant={activeTab === 'validations' ? 'default' : 'outline'}
            size="sm"
            onClick={() => setActiveTab('validations')}
            data-testid="history-tab-validations"
          >
            Ticket Validations
          </Button>
        </div>

        {activeTab === 'disruptions' && (
          <section
            role="tabpanel"
            id="history-panel-disruptions"
            aria-labelledby="history-tab-disruptions"
            className="space-y-4"
          >
            <div className="bg-white p-4 rounded-xl shadow-sm border border-gray-200 space-y-4">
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
                  disabled={disruptionHistoryQuery.isFetching || isDisruptionRangeInvalid}
                >
                  {disruptionHistoryQuery.isFetching ? 'Refreshing...' : 'Refresh'}
                </Button>
              </div>

              <div className="flex flex-wrap items-end gap-3 pt-3 border-t border-gray-100">
                <div className="space-y-1">
                  <Label htmlFor="disruption-history-from">From</Label>
                  <Input
                    id="disruption-history-from"
                    type="datetime-local"
                    value={disruptionFrom}
                    onChange={(e) => setDisruptionFrom(e.target.value)}
                    className="w-56"
                    data-testid="disruption-from-input"
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="disruption-history-to">To</Label>
                  <Input
                    id="disruption-history-to"
                    type="datetime-local"
                    value={disruptionTo}
                    onChange={(e) => setDisruptionTo(e.target.value)}
                    className="w-56"
                    data-testid="disruption-to-input"
                  />
                </div>
                {hasDisruptionTimeFilters && (
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setDisruptionFrom('');
                      setDisruptionTo('');
                    }}
                    data-testid="disruption-clear-range-button"
                  >
                    Clear range
                  </Button>
                )}
              </div>
            </div>

            {isDisruptionRangeInvalid && (
              <Alert variant="destructive">
                <AlertDescription>
                  The &ldquo;From&rdquo; date/time must not be after &ldquo;To&rdquo;.
                </AlertDescription>
              </Alert>
            )}

            {!isDisruptionRangeInvalid && disruptionHistoryQuery.isPending && (
              <p role="status" className="text-sm text-gray-600">Loading disruption history...</p>
            )}

            {!isDisruptionRangeInvalid && disruptionHistoryQuery.isError && (
              <Alert variant="destructive">
                <AlertDescription>
                  {disruptionHistoryQuery.error instanceof StaffApiError
                    ? disruptionHistoryQuery.error.message
                    : 'Unable to load disruption history.'}
                </AlertDescription>
              </Alert>
            )}

            {!isDisruptionRangeInvalid && disruptionHistoryQuery.isSuccess && (
              <>
                {disruptionHistoryQuery.data.length >= HISTORY_LIMIT && (
                  <p
                    role="status"
                    className="text-xs text-gray-600 bg-gray-100 border border-gray-200 rounded-lg px-3 py-2"
                    data-testid="disruption-history-limit-notice"
                  >
                    Showing the most recent {HISTORY_LIMIT} entries. Refine the date or event filters to inspect older records.
                  </p>
                )}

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
              </>
            )}
          </section>
        )}

        {activeTab === 'validations' && (
          <section
            role="tabpanel"
            id="history-panel-validations"
            aria-labelledby="history-tab-validations"
            className="space-y-4"
          >
            <div className="bg-white p-4 rounded-xl shadow-sm border border-gray-200 flex flex-wrap items-end justify-between gap-4">
              <div className="flex flex-wrap items-end gap-3">
                <div className="space-y-1">
                  <Label htmlFor="validation-service-date">Service Date</Label>
                  <Input
                    id="validation-service-date"
                    type="date"
                    value={serviceDateFilter}
                    onChange={(e) => setServiceDateFilter(e.target.value)}
                    className="w-44"
                    data-testid="validation-service-date-input"
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="validation-history-from">From</Label>
                  <Input
                    id="validation-history-from"
                    type="datetime-local"
                    value={validationFrom}
                    onChange={(e) => setValidationFrom(e.target.value)}
                    className="w-56"
                    data-testid="validation-from-input"
                  />
                </div>
                <div className="space-y-1">
                  <Label htmlFor="validation-history-to">To</Label>
                  <Input
                    id="validation-history-to"
                    type="datetime-local"
                    value={validationTo}
                    onChange={(e) => setValidationTo(e.target.value)}
                    className="w-56"
                    data-testid="validation-to-input"
                  />
                </div>
                {hasValidationFilters && (
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setServiceDateFilter('');
                      setValidationFrom('');
                      setValidationTo('');
                    }}
                    data-testid="validation-clear-filters-button"
                  >
                    Clear filters
                  </Button>
                )}
              </div>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() => validationHistoryQuery.refetch()}
                disabled={validationHistoryQuery.isFetching || isValidationRangeInvalid}
              >
                {validationHistoryQuery.isFetching ? 'Refreshing...' : 'Refresh'}
              </Button>
            </div>

            {isValidationRangeInvalid && (
              <Alert variant="destructive">
                <AlertDescription>
                  The &ldquo;From&rdquo; date/time must not be after &ldquo;To&rdquo;.
                </AlertDescription>
              </Alert>
            )}

            {!isValidationRangeInvalid && validationHistoryQuery.isPending && (
              <p role="status" className="text-sm text-gray-600">Loading validation history...</p>
            )}

            {!isValidationRangeInvalid && validationHistoryQuery.isError && (
              <Alert variant="destructive">
                <AlertDescription>
                  {validationHistoryQuery.error instanceof StaffApiError
                    ? validationHistoryQuery.error.message
                    : 'Unable to load validation history.'}
                </AlertDescription>
              </Alert>
            )}

            {!isValidationRangeInvalid && validationHistoryQuery.isSuccess && (
              <>
                {validationHistoryQuery.data.length >= HISTORY_LIMIT && (
                  <p
                    role="status"
                    className="text-xs text-gray-600 bg-gray-100 border border-gray-200 rounded-lg px-3 py-2"
                    data-testid="validation-history-limit-notice"
                  >
                    Showing the most recent {HISTORY_LIMIT} entries. Refine the date filters to inspect older records.
                  </p>
                )}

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
              </>
            )}
          </section>
        )}
      </div>
    </div>
  );
}
