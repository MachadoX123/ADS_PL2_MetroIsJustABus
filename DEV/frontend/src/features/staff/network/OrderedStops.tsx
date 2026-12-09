import { useId, useState, type ReactNode } from 'react';
import { Button } from '../../../components/ui/button';
import { Label } from '../../../components/ui/label';
import type { StaffStop } from './staffNetworkApi';

interface OrderedStopsProps {
  stopIds: string[];
  stops: StaffStop[];
  onChange: (stopIds: string[]) => void;
  allowedStopIds?: ReadonlySet<string>;
  renderStopFields?: (stopId: string, name: string) => ReactNode;
}

export function OrderedStops({ stopIds, stops, onChange, allowedStopIds, renderStopFields }: OrderedStopsProps) {
  const id = useId();
  const [selectedId, setSelectedId] = useState('');
  const names = new Map(stops.map((stop) => [stop.id, stop]));
  const included = new Set(stopIds);
  const available = stops.filter((stop) =>
    stop.isActive && !included.has(stop.id) && (!allowedStopIds || allowedStopIds.has(stop.id)));
  const selectedStop = available.find((stop) => stop.id === selectedId);

  function moveStop(index: number, position: number) {
    const reordered = [...stopIds];
    const [stopId] = reordered.splice(index, 1);
    reordered.splice(position, 0, stopId);
    onChange(reordered);
  }

  return (
    <div className="space-y-3">
      <div className="space-y-2">
        <Label htmlFor={id}>Stop to add</Label>
        <div className="flex flex-wrap gap-2">
          <select
            id={id}
            className="min-w-0 flex-1 rounded-md border border-gray-300 bg-white px-3 py-2 text-sm"
            value={selectedStop?.id ?? ''}
            onChange={(event) => setSelectedId(event.target.value)}
          >
            <option value="">{available.length ? 'Select an active stop' : 'No active stops available'}</option>
            {available.map((stop) => <option key={stop.id} value={stop.id}>{stop.name}</option>)}
          </select>
          <Button
            type="button"
            variant="outline"
            disabled={!selectedStop}
            onClick={() => {
              if (selectedStop) {
                onChange([...stopIds, selectedStop.id]);
                setSelectedId('');
              }
            }}
          >
            Add stop
          </Button>
        </div>
      </div>
      {stopIds.length === 0 ? (
        <p className="text-sm text-gray-600">No stops in this route.</p>
      ) : (
        <ol aria-label="Ordered stops" className="list-decimal space-y-2 pl-6">
          {stopIds.map((stopId, index) => {
            const stop = names.get(stopId);
            const name = stop?.name ?? stopId;
            return (
              <li key={stopId} className="pl-1">
                <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-gray-200 p-2">
                  <span className="min-w-0 break-words text-sm text-gray-900">
                    {name}{stop?.isActive === false && ' (inactive)'}
                    {allowedStopIds && !allowedStopIds.has(stopId) && ' (outside route)'}
                  </span>
                  {renderStopFields?.(stopId, name)}
                  <div className="flex flex-wrap gap-1">
                    <Button type="button" size="sm" variant="outline" aria-label={`Move ${name} up`}
                      disabled={index === 0} onClick={() => moveStop(index, index - 1)}>
                      Up
                    </Button>
                    <Button type="button" size="sm" variant="outline" aria-label={`Move ${name} down`}
                      disabled={index === stopIds.length - 1} onClick={() => moveStop(index, index + 1)}>
                      Down
                    </Button>
                    <Button type="button" size="sm" variant="ghost" aria-label={`Remove ${name}`}
                      onClick={() => onChange(stopIds.filter((id) => id !== stopId))}>
                      Remove
                    </Button>
                  </div>
                </div>
              </li>
            );
          })}
        </ol>
      )}
    </div>
  );
}
