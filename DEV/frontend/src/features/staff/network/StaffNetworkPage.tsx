import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Button } from '../../../components/ui/button';
import { cn } from '../../../lib/utils';
import { useAuthStore } from '../../auth/useAuthStore';
import { NetworkErrorMessage } from './NetworkFields';
import { StaffLineEditor } from './StaffLineEditor';
import { StaffStopEditor } from './StaffStopEditor';
import { staffNetworkApi, type StaffLine } from './staffNetworkApi';
import { staffNetworkKeys } from './useStaffNetwork';

export function StaffNetworkPage() {
  const token = useAuthStore((state) => state.token) ?? '';
  const [resource, setResource] = useState<'line' | 'stop'>('line');
  const [lineId, setLineId] = useState<string | null>(null);
  const [stopId, setStopId] = useState<string | null>(null);
  const lines = useQuery({
    queryKey: staffNetworkKeys.lines,
    queryFn: ({ signal }) => staffNetworkApi.listLines(token, signal),
  });
  const stops = useQuery({
    queryKey: staffNetworkKeys.stops,
    queryFn: ({ signal }) => staffNetworkApi.listStops(token, signal),
  });

  const viewingLines = resource === 'line';
  const error = viewingLines ? lines.error ?? stops.error : stops.error;
  const loading = stops.isPending || (viewingLines && lines.isPending);

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-5xl space-y-5">
        <div>
          <div className="flex flex-wrap gap-4 text-sm font-medium text-blue-700">
            <Link className="hover:underline" to="/staff">Staff dashboard</Link>
            <Link className="hover:underline" to="/staff/schedules">Manage schedules and trips</Link>
          </div>
          <h1 className="mt-2 text-2xl font-bold text-gray-900">Network management</h1>
        </div>
        <div className="flex gap-2" role="group" aria-label="Network resources">
          <Button type="button" aria-pressed={viewingLines} variant={viewingLines ? 'default' : 'outline'}
            onClick={() => setResource('line')}>
            Lines
          </Button>
          <Button type="button" aria-pressed={!viewingLines} variant={viewingLines ? 'outline' : 'default'}
            onClick={() => setResource('stop')}>
            Stops
          </Button>
        </div>
        {error ? (
          <div className="space-y-3">
            <NetworkErrorMessage error={error} />
            <Button type="button" variant="outline" onClick={() => {
              if (lines.isError && viewingLines) void lines.refetch();
              if (stops.isError) void stops.refetch();
            }}>
              Retry
            </Button>
          </div>
        ) : loading ? (
          <p role="status" className="text-sm text-gray-600">Loading network…</p>
        ) : (
          <div className="grid items-start gap-4 md:grid-cols-[minmax(12rem,1fr)_2fr]">
            {viewingLines ? (
              <>
                <ResourceList resource="line" items={lines.data ?? []} selected={lineId} onSelect={setLineId} />
                <StaffLineEditor
                  key={lineId ?? 'new-line'}
                  token={token}
                  line={lines.data?.find((line) => line.id === lineId)}
                  stops={stops.data ?? []}
                  onCreated={setLineId}
                />
              </>
            ) : (
              <>
                <ResourceList resource="stop" items={stops.data ?? []} selected={stopId} onSelect={setStopId} />
                <StaffStopEditor
                  key={stopId ?? 'new-stop'}
                  token={token}
                  stop={stops.data?.find((stop) => stop.id === stopId)}
                  onCreated={setStopId}
                />
              </>
            )}
          </div>
        )}
      </div>
    </div>
  );
}

interface ResourceListProps {
  resource: 'line' | 'stop';
  items: StaffLine[];
  selected: string | null;
  onSelect: (id: string | null) => void;
}

function ResourceList({ resource, items, selected, onSelect }: ResourceListProps) {
  return (
    <section className="rounded-xl border border-gray-200 bg-white p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold">{resource === 'line' ? 'Lines' : 'Stops'}</h2>
        <Button type="button" variant="outline" size="sm" onClick={() => onSelect(null)}>New {resource}</Button>
      </div>
      {items.length === 0 ? (
        <p className="text-sm text-gray-600">No {resource}s yet.</p>
      ) : (
        <ul className="space-y-1">
          {items.map((item) => (
            <li key={item.id}>
              <button
                type="button"
                aria-pressed={selected === item.id}
                className={cn(
                  'flex w-full items-center justify-between gap-2 rounded-md p-2 text-left text-sm hover:bg-gray-100',
                  selected === item.id && 'bg-blue-50 text-blue-900',
                )}
                onClick={() => onSelect(item.id)}
              >
                <span className="min-w-0 break-words font-medium">{item.name}</span>
                <span className="shrink-0 text-xs text-gray-600">{item.isActive ? 'Active' : 'Inactive'}</span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
