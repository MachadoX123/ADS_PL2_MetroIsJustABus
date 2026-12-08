import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useDisruptions, useResolveDisruption } from './useDisruptionsApi';
import { Button } from '../../components/ui/button';
import type { Disruption, DisruptionStatus } from '../../types/disruption';

const STATUS_STYLES: Record<DisruptionStatus, string> = {
  ACTIVE: 'bg-red-100 text-red-800',
  RESOLVED: 'bg-gray-100 text-gray-600',
};

const TYPE_STYLES: Record<string, string> = {
  DELAY: 'bg-amber-100 text-amber-800',
  CANCELLATION: 'bg-red-100 text-red-800',
  DIVERSION: 'bg-blue-100 text-blue-800',
  OTHER: 'bg-gray-100 text-gray-800',
};

function DisruptionRow({ disruption }: { disruption: Disruption }) {
  const navigate = useNavigate();
  const resolveMutation = useResolveDisruption();

  const handleResolve = (e: React.MouseEvent) => {
    e.stopPropagation();
    if (disruption.status === 'ACTIVE') {
      resolveMutation.mutate(disruption.id);
    }
  };

  // Human-readable target label based on scope
  const targetLabel = (() => {
    switch (disruption.scopeType) {
      case 'LINE':
        return disruption.lineName ?? disruption.lineId ?? '—';
      case 'STOPS':
        return disruption.stopNames && disruption.stopNames.length > 0
          ? disruption.stopNames.join(', ')
          : (disruption.stopIds ?? []).join(', ');
      case 'TRIPS':
        return disruption.plannedTripLabel ?? disruption.plannedTripId ?? '—';
      case 'PERIOD':
        return 'Time period';
      default:
        return '—';
    }
  })();

  return (
    <tr
      className="border-b border-gray-200 hover:bg-gray-50 cursor-pointer"
      onClick={() => navigate(`/staff/disruptions/${disruption.id}`)}
      data-testid="disruption-row"
    >
      <td className="px-4 py-3">
        <span className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${TYPE_STYLES[disruption.type]}`}>
          {disruption.type}
        </span>
      </td>
      <td className="max-w-xs truncate px-4 py-3 text-sm text-gray-900" title={disruption.message}>
        <Link to={`/staff/disruptions/${disruption.id}`} onClick={(event) => event.stopPropagation()}
          className="font-medium text-blue-700 hover:underline">
          {disruption.message}
        </Link>
      </td>
      <td className="px-4 py-3 text-sm text-gray-600 max-w-xs truncate" title={targetLabel}>{targetLabel}</td>
      <td className="px-4 py-3">
        <span className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${STATUS_STYLES[disruption.status]}`}>
          {disruption.status}
        </span>
      </td>
      <td className="px-4 py-3 text-sm text-gray-500">
        {new Date(disruption.createdAt).toLocaleString()}
      </td>
      <td className="px-4 py-3">
        {disruption.status === 'ACTIVE' && (
          <Button size="sm" variant="outline" onClick={handleResolve} data-testid="resolve-button">
            Resolve
          </Button>
        )}
      </td>
    </tr>
  );
}

export function DisruptionsList() {
  const [statusFilter, setStatusFilter] = useState<DisruptionStatus | undefined>(undefined);
  const { data: disruptions, isLoading, error } = useDisruptions(statusFilter);

  return (
    <div className="max-w-7xl mx-auto px-4 py-8">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-gray-900">Disruption Management</h1>
        <Link to="/staff/disruptions/new">
          <Button data-testid="new-disruption-button">New Disruption</Button>
        </Link>
      </div>

      <div className="mb-4 flex gap-2">
        <Button
          variant={statusFilter === undefined ? 'default' : 'outline'}
          size="sm"
          onClick={() => setStatusFilter(undefined)}
        >
          All
        </Button>
        <Button
          variant={statusFilter === 'ACTIVE' ? 'default' : 'outline'}
          size="sm"
          onClick={() => setStatusFilter('ACTIVE')}
        >
          Active
        </Button>
        <Button
          variant={statusFilter === 'RESOLVED' ? 'default' : 'outline'}
          size="sm"
          onClick={() => setStatusFilter('RESOLVED')}
        >
          Resolved
        </Button>
      </div>

      {isLoading && <p className="text-gray-600">Loading disruptions...</p>}
      {error && <p className="text-red-600">Error loading disruptions: {error.message}</p>}

      {disruptions && (
        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <table className="w-full">
            <thead className="bg-gray-50 text-left text-xs font-semibold text-gray-500 uppercase">
              <tr>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Message</th>
                <th className="px-4 py-3">Target</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3">Actions</th>
              </tr>
            </thead>
            <tbody>
              {disruptions.map((d) => (
                <DisruptionRow key={d.id} disruption={d} />
              ))}
              {disruptions.length === 0 && (
                <tr>
                  <td colSpan={6} className="px-4 py-8 text-center text-gray-500">
                    No disruptions found.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
