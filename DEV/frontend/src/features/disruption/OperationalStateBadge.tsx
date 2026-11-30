import React from 'react';
import type { OperationalState } from '../../types/disruption';

const STATE_STYLES: Record<OperationalState, string> = {
  NORMAL: 'bg-green-100 text-green-800',
  DELAYED: 'bg-amber-100 text-amber-800',
  CANCELLED: 'bg-red-100 text-red-800',
  DIVERTED: 'bg-orange-100 text-orange-800',
};

export function OperationalStateBadge({ state }: { state: OperationalState }) {
  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium capitalize ${STATE_STYLES[state]}`}
      data-testid="operational-state-badge"
      data-state={state}
    >
      {state.toLowerCase()}
    </span>
  );
}
