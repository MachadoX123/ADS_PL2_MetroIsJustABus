import { useState, useMemo } from 'react';
import { useSubscriptions, useCreateSubscription, useCancelSubscription } from '../features/notifications/api/useNotificationsApi';
import { useAllLines } from '../features/network/useLinesApi';
import { useAllStops, useStopsByLineId } from '../features/network/useStopsApi';
import { useSchedulesByLineIdWithDetails, useAllPlannedTrips } from '../features/network/useSchedulesApi';
import type { TargetType } from '../types/notifications';
import type { PlannedTrip } from '../types/network';

const TARGET_TYPE_LABELS: Record<TargetType, string> = {
  LINE: 'Line',
  STOP: 'Stop',
  TRIP: 'Trip',
  OCCURRENCE: 'Single occurrence',
};

function tripLabel(trip: PlannedTrip): string {
  return `Trip ${trip.tripNumber} (${trip.direction})`;
}

export function Subscriptions() {
  const { data: subscriptions, isLoading, error } = useSubscriptions();
  const { data: lines } = useAllLines();
  const { data: allStops } = useAllStops();
  const createMutation = useCreateSubscription();
  const cancelMutation = useCancelSubscription();

  const [targetType, setTargetType] = useState<TargetType>('LINE');
  const [lineId, setLineId] = useState('');
  const [stopId, setStopId] = useState('');
  const [tripId, setTripId] = useState('');
  const [occurrenceDate, setOccurrenceDate] = useState('');

  // Stops filtered by selected line (when a line is chosen for STOP/TRIP/OCCURRENCE)
  const { data: lineStops } = useStopsByLineId(
    targetType !== 'LINE' && lineId ? lineId : undefined
  );
  // Schedules with planned trips for the selected line (form select options)
  const { data: schedules } = useSchedulesByLineIdWithDetails(
    targetType === 'TRIP' || targetType === 'OCCURRENCE' ? lineId || undefined : undefined
  );

  const trips: PlannedTrip[] = useMemo(() => {
    if (!schedules) return [];
    return schedules.flatMap((s) => s.plannedTrips);
  }, [schedules]);

  // Planned trips of all lines, so TRIP/OCCURRENCE subscriptions in the list
  // resolve to a readable name even when no line is selected in the form
  const { data: allTrips } = useAllPlannedTrips(lines);

  const stopsToShow = lineId && lineStops ? lineStops : allStops;

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    let finalTargetId = '';
    if (targetType === 'LINE') finalTargetId = lineId;
    else if (targetType === 'STOP') finalTargetId = stopId;
    else finalTargetId = tripId; // TRIP or OCCURRENCE

    createMutation.mutate({
      targetType,
      targetId: finalTargetId,
      occurrenceDate: targetType === 'OCCURRENCE' ? occurrenceDate : undefined,
    });
    setLineId('');
    setStopId('');
    setTripId('');
    setOccurrenceDate('');
  };

  // Build lookup maps for display names
  const lineNames = useMemo(() => {
    const m = new Map<string, string>();
    lines?.forEach((l) => m.set(l.id, l.name));
    return m;
  }, [lines]);

  const stopNames = useMemo(() => {
    const m = new Map<string, string>();
    allStops?.forEach((s) => m.set(s.id, s.name));
    return m;
  }, [allStops]);

  const tripNames = useMemo(() => {
    const m = new Map<string, string>();
    (allTrips ?? trips).forEach((t) => m.set(t.id, tripLabel(t)));
    return m;
  }, [allTrips, trips]);

  const resolveTargetName = (sub: { targetType: TargetType; targetId: string }): string => {
    if (sub.targetType === 'LINE') return lineNames.get(sub.targetId) ?? sub.targetId;
    if (sub.targetType === 'STOP') return stopNames.get(sub.targetId) ?? sub.targetId;
    return tripNames.get(sub.targetId) ?? sub.targetId;
  };

  const canSubmit =
    (targetType === 'LINE' && lineId) ||
    (targetType === 'STOP' && stopId) ||
    (targetType === 'TRIP' && tripId) ||
    (targetType === 'OCCURRENCE' && tripId && occurrenceDate);

  if (isLoading) return <div className="p-8 text-gray-500">Loading subscriptions...</div>;
  if (error) return <div className="p-8 text-red-600">Error: {error.message}</div>;

  return (
    <div className="max-w-3xl mx-auto p-6">
      <h1 className="text-2xl font-bold mb-6">My Subscriptions</h1>

      <form onSubmit={handleCreate} className="bg-white p-4 rounded-lg shadow mb-6 space-y-3">
        <div className="flex gap-3 flex-wrap">
          <select
            value={targetType}
            onChange={(e) => {
              setTargetType(e.target.value as TargetType);
              setLineId(''); setStopId(''); setTripId(''); setOccurrenceDate('');
            }}
            className="border rounded px-3 py-2"
          >
            {(Object.keys(TARGET_TYPE_LABELS) as TargetType[]).map((t) => (
              <option key={t} value={t}>{TARGET_TYPE_LABELS[t]}</option>
            ))}
          </select>

          {targetType === 'LINE' && (
            <select
              value={lineId}
              onChange={(e) => setLineId(e.target.value)}
              className="flex-1 border rounded px-3 py-2"
              required
            >
              <option value="">Select a line...</option>
              {lines?.map((l) => (
                <option key={l.id} value={l.id}>{l.name}</option>
              ))}
            </select>
          )}

          {targetType === 'STOP' && (
            <>
              <select
                value={lineId}
                onChange={(e) => { setLineId(e.target.value); setStopId(''); }}
                className="border rounded px-3 py-2"
              >
                <option value="">All stops</option>
                {lines?.map((l) => (
                  <option key={l.id} value={l.id}>{l.name}</option>
                ))}
              </select>
              <select
                value={stopId}
                onChange={(e) => setStopId(e.target.value)}
                className="flex-1 border rounded px-3 py-2"
                required
              >
                <option value="">Select a stop...</option>
                {stopsToShow?.map((s) => (
                  <option key={s.id} value={s.id}>{s.name}</option>
                ))}
              </select>
            </>
          )}

          {(targetType === 'TRIP' || targetType === 'OCCURRENCE') && (
            <>
              <select
                value={lineId}
                onChange={(e) => { setLineId(e.target.value); setTripId(''); }}
                className="border rounded px-3 py-2"
                required
              >
                <option value="">Select a line...</option>
                {lines?.map((l) => (
                  <option key={l.id} value={l.id}>{l.name}</option>
                ))}
              </select>
              <select
                value={tripId}
                onChange={(e) => setTripId(e.target.value)}
                className="flex-1 border rounded px-3 py-2"
                required
                disabled={!lineId || trips.length === 0}
              >
                <option value="">
                  {!lineId ? 'Select a line first' : trips.length === 0 ? 'No trips available' : 'Select a trip...'}
                </option>
                {trips.map((t) => (
                  <option key={t.id} value={t.id}>{tripLabel(t)}</option>
                ))}
              </select>
              {targetType === 'OCCURRENCE' && (
                <input
                  type="date"
                  value={occurrenceDate}
                  onChange={(e) => setOccurrenceDate(e.target.value)}
                  className="border rounded px-3 py-2"
                  required
                />
              )}
            </>
          )}

          <button
            type="submit"
            disabled={createMutation.isPending || !canSubmit}
            className="bg-blue-600 text-white px-4 py-2 rounded hover:bg-blue-700 disabled:opacity-50"
          >
            Subscribe
          </button>
        </div>
        {createMutation.isError && (
          <p className="text-red-600 text-sm">{createMutation.error.message}</p>
        )}
      </form>

      {subscriptions && subscriptions.length === 0 ? (
        <p className="text-gray-500">You have no active subscriptions.</p>
      ) : (
        <ul className="space-y-2">
          {subscriptions?.map((sub) => (
            <li key={sub.id} className="bg-white p-4 rounded-lg shadow flex justify-between items-center">
              <div>
                <span className="font-medium">{TARGET_TYPE_LABELS[sub.targetType]}</span>
                <span className="text-gray-700 text-sm ml-2">{resolveTargetName(sub)}</span>
                {sub.occurrenceDate && (
                  <span className="text-gray-400 text-sm ml-2">{sub.occurrenceDate}</span>
                )}
              </div>
              <button
                onClick={() => cancelMutation.mutate(sub.id)}
                className="text-red-600 hover:text-red-800 text-sm"
              >
                Cancel
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
