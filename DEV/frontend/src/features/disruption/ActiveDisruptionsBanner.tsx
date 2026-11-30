import React, { useState } from 'react';
import { useDisruptions } from './useDisruptionsApi';
import type { Disruption } from '../../types/disruption';

const TYPE_STYLES: Record<Disruption['type'], string> = {
  DELAY: 'bg-amber-100 text-amber-900 border-amber-400',
  CANCELLATION: 'bg-red-100 text-red-900 border-red-400',
  DIVERSION: 'bg-orange-100 text-orange-900 border-orange-400',
  OTHER: 'bg-yellow-100 text-yellow-900 border-yellow-400',
};

function targetLabel(d: Disruption): string {
  switch (d.scopeType) {
    case 'LINE':
      return d.lineName ?? 'a line';
    case 'STOPS':
      return d.stopNames && d.stopNames.length > 0
        ? d.stopNames.length === 1
          ? d.stopNames[0]
          : `${d.stopNames.length} stops`
        : 'some stops';
    case 'TRIPS':
      return d.plannedTripLabel ?? 'a trip';
    case 'PERIOD':
      return 'a time period';
    default:
      return '';
  }
}

export function ActiveDisruptionsBanner() {
  const { data: disruptions, isLoading } = useDisruptions('ACTIVE');
  const [dismissed, setDismissed] = useState(false);

  if (isLoading || dismissed || !disruptions || disruptions.length === 0) {
    return null;
  }

  return (
    <div
      className="mb-4 rounded-lg border-2 border-red-400 bg-red-50 p-4 shadow-sm"
      data-testid="active-disruptions-banner"
      role="alert"
    >
      <div className="flex items-start justify-between">
        <h3 className="text-sm font-bold text-red-900 uppercase tracking-wide">
          {disruptions.length} active disruption{disruptions.length > 1 ? 's' : ''}
        </h3>
        <button
          type="button"
          onClick={() => setDismissed(true)}
          className="text-red-400 hover:text-red-600 text-sm"
          aria-label="Dismiss"
        >
          Dismiss
        </button>
      </div>
      <ul className="mt-2 space-y-2">
        {disruptions.map((d) => (
          <li key={d.id} className={`rounded border px-3 py-2 text-sm ${TYPE_STYLES[d.type]}`}>
            <span className="font-medium uppercase text-xs mr-2">{d.type}</span>
            <span>{d.message}</span>
            <span className="block text-xs mt-0.5 opacity-80">
              Affects: {targetLabel(d)}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
