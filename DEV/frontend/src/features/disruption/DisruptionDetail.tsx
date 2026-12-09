import React from 'react';
import { useParams, useNavigate, Link } from 'react-router-dom';
import { useDisruption, useDisruptionHistory, useResolveDisruption } from './useDisruptionsApi';
import { Alert, AlertDescription } from '../../components/ui/alert';
import { Button } from '../../components/ui/button';
import type {
  DisruptionHistoryEventType,
  DisruptionType,
  DisruptionScope,
  DisruptionStatus,
} from '../../types/disruption';

const TYPE_STYLES: Record<DisruptionType, string> = {
  DELAY: 'bg-amber-100 text-amber-800',
  CANCELLATION: 'bg-red-100 text-red-800',
  DIVERSION: 'bg-blue-100 text-blue-800',
  OTHER: 'bg-gray-100 text-gray-800',
};

const STATUS_STYLES: Record<DisruptionStatus, string> = {
  ACTIVE: 'bg-red-100 text-red-800',
  RESOLVED: 'bg-gray-100 text-gray-600',
};

const HISTORY_EVENT_STYLES: Record<DisruptionHistoryEventType, string> = {
  CREATED: 'bg-blue-100 text-blue-800',
  UPDATED: 'bg-amber-100 text-amber-800',
  RESOLVED: 'bg-green-100 text-green-800',
  BASELINE: 'bg-gray-100 text-gray-700',
};

const SCOPE_LABELS: Record<DisruptionScope, string> = {
  LINE: 'Complete Line',
  STOPS: 'Individual Stops',
  TRIPS: 'Particular Trips',
  PERIOD: 'Period of Operation',
};

function DetailRow({ label, value }: { label: string; value: React.ReactNode }) {
  return (
    <div className="flex py-3 border-b border-gray-100">
      <dt className="w-40 shrink-0 text-sm font-medium text-gray-500">{label}</dt>
      <dd className="text-sm text-gray-900">{value}</dd>
    </div>
  );
}

export function DisruptionDetail() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { data: disruption, isLoading, error } = useDisruption(id || '');
  const {
    data: history,
    isLoading: isHistoryLoading,
    error: historyError,
  } = useDisruptionHistory(id || '');
  const resolveMutation = useResolveDisruption();

  if (isLoading) {
    return <div className="max-w-2xl mx-auto px-4 py-8 text-gray-600">Loading disruption...</div>;
  }

  if (error || !disruption) {
    return (
      <div className="max-w-2xl mx-auto px-4 py-8">
        <p className="text-red-600 mb-4">Error loading disruption: {error?.message || 'Not found'}</p>
        <Button variant="outline" onClick={() => navigate('/staff/disruptions')}>Back to list</Button>
      </div>
    );
  }

  const handleResolve = () => {
    if (disruption.status === 'ACTIVE') {
      resolveMutation.mutate(disruption.id);
    }
  };

  return (
    <div className="max-w-2xl mx-auto px-4 py-8">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Disruption Details</h1>
        <Link to="/staff/disruptions">
          <Button variant="outline" size="sm">Back to list</Button>
        </Link>
      </div>

      <div className="bg-white rounded-xl shadow-sm border border-gray-200 p-6" data-testid="disruption-detail">
        <div className="flex items-center gap-3 mb-6">
          <span className={`inline-flex items-center px-3 py-1 rounded text-sm font-medium ${TYPE_STYLES[disruption.type]}`} data-testid="detail-type">
            {disruption.type}
          </span>
          <span className={`inline-flex items-center px-3 py-1 rounded text-sm font-medium ${STATUS_STYLES[disruption.status]}`} data-testid="detail-status">
            {disruption.status}
          </span>
        </div>

        <dl>
          <DetailRow label="Message" value={disruption.message} />
          <DetailRow label="Scope" value={SCOPE_LABELS[disruption.scopeType]} />
          {disruption.scopeType === 'LINE' && disruption.lineId && (
            <DetailRow
              label="Line"
              value={
                <Link to={`/lines/${disruption.lineId}`} className="text-blue-600 hover:underline font-medium">
                  {disruption.lineName ?? disruption.lineId}
                </Link>
              }
            />
          )}
          {disruption.scopeType === 'STOPS' && disruption.stopIds && disruption.stopIds.length > 0 && (
            <DetailRow
              label={`Stops (${disruption.stopIds.length})`}
              value={
                <div className="space-y-1">
                  {disruption.stopIds.map((stopId, i) => (
                    <Link key={stopId} to={`/stops/${stopId}`} className="block text-blue-600 hover:underline text-sm">
                      {disruption.stopNames?.[i] ?? stopId}
                    </Link>
                  ))}
                </div>
              }
            />
          )}
          {disruption.scopeType === 'TRIPS' && disruption.plannedTripId && (
            <DetailRow
              label="Trip"
              value={
                <span className="font-medium text-gray-900">
                  {disruption.plannedTripLabel ?? disruption.plannedTripId}
                </span>
              }
            />
          )}
          <DetailRow
            label="Period"
            value={
              disruption.startTime || disruption.endTime
                ? `${disruption.startTime ? new Date(disruption.startTime).toLocaleString() : '—'} → ${disruption.endTime ? new Date(disruption.endTime).toLocaleString() : '—'}`
                : 'No period restriction (applies indefinitely)'
            }
          />
          <DetailRow label="Created at" value={new Date(disruption.createdAt).toLocaleString()} />
          <DetailRow label="Updated at" value={new Date(disruption.updatedAt).toLocaleString()} />
          {disruption.resolvedAt && (
            <DetailRow label="Resolved at" value={new Date(disruption.resolvedAt).toLocaleString()} />
          )}
          <DetailRow label="ID" value={<code className="text-xs text-gray-400">{disruption.id}</code>} />
        </dl>

        {disruption.status === 'ACTIVE' && (
          <div className="mt-6 flex flex-wrap items-center gap-3 border-t border-gray-200 pt-4">
            <Link to={`/staff/disruptions/${disruption.id}/edit`}
              className="inline-flex h-10 items-center rounded-md border border-gray-300 px-4 text-sm font-medium text-gray-800 hover:bg-gray-100">
              Edit Disruption
            </Link>
            <Button onClick={handleResolve} disabled={resolveMutation.isPending} data-testid="detail-resolve-button">
              {resolveMutation.isPending ? 'Resolving...' : 'Resolve Disruption'}
            </Button>
            {resolveMutation.error && <p role="alert" className="w-full text-sm text-red-700">{resolveMutation.error.message}</p>}
          </div>
        )}
      </div>

      <div
        className="bg-white rounded-xl shadow-sm border border-gray-200 p-6 mt-6"
        data-testid="disruption-revision-history"
      >
        <div className="flex items-center justify-between mb-4">
          <h2 className="text-lg font-semibold text-gray-900">Revision History</h2>
          <Link to="/staff/history" className="text-xs font-medium text-blue-600 hover:underline">
            All activity history →
          </Link>
        </div>

        {isHistoryLoading && (
          <p role="status" className="text-sm text-gray-600">Loading revision history...</p>
        )}

        {historyError && (
          <Alert variant="destructive">
            <AlertDescription>
              Unable to load revision history: {historyError.message}
            </AlertDescription>
          </Alert>
        )}

        {history && history.length === 0 && (
          <p className="text-sm text-gray-500">No revision history recorded.</p>
        )}

        {history && history.length > 0 && (
          <ol className="divide-y divide-gray-100">
            {history.map((entry) => (
              <li key={entry.id} className="py-3 space-y-1.5" data-testid="disruption-revision-item">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-semibold text-gray-500">v{entry.version}</span>
                    <span
                      className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${HISTORY_EVENT_STYLES[entry.eventType]}`}
                    >
                      {entry.eventType}
                    </span>
                    <span
                      className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${STATUS_STYLES[entry.status]}`}
                    >
                      {entry.status}
                    </span>
                  </div>
                  <time className="text-xs text-gray-500" dateTime={entry.changedAt}>
                    {new Date(entry.changedAt).toLocaleString()}
                  </time>
                </div>
                <p className="text-sm text-gray-900">{entry.message}</p>
              </li>
            ))}
          </ol>
        )}
      </div>
    </div>
  );
}
