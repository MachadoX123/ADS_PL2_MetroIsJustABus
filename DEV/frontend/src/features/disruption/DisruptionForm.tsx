import React, { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useCreateDisruption, useUpdateDisruption } from './useDisruptionsApi';
import { useAllLines } from '../network/useLinesApi';
import { useAllStops } from '../network/useStopsApi';
import { useSchedulesByLineIdWithDetails } from '../network/useSchedulesApi';
import { useAuthStore } from '../auth/useAuthStore';
import { staffNetworkApi } from '../staff/network/staffNetworkApi';
import { staffNetworkKeys } from '../staff/network/useStaffNetwork';
import { Button } from '../../components/ui/button';
import { Input } from '../../components/ui/input';
import { Label } from '../../components/ui/label';
import {
  UpdateDisruptionRequestSchema, type Disruption, type DisruptionScope, type DisruptionType,
  type UpdateDisruptionRequest,
} from '../../types/disruption';
import { DisruptionApiError } from './disruptionApi';

function localDateTime(instant: string | null | undefined) {
  if (!instant) return '';
  const date = new Date(instant);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
}

export function DisruptionForm({ disruption }: { disruption?: Disruption }) {
  const navigate = useNavigate();
  const createMutation = useCreateDisruption();
  const updateMutation = useUpdateDisruption();
  const token = useAuthStore((state) => state.token) ?? '';
  // Compare only with the values this edit started from, including after a background refetch.
  const [original] = useState(disruption);
  const returnTo = original ? `/staff/disruptions/${original.id}` : '/staff/disruptions';
  const isPending = createMutation.isPending || updateMutation.isPending;
  const isResolved = updateMutation.error instanceof DisruptionApiError
    && updateMutation.error.code === 'DISRUPTION_ALREADY_RESOLVED';

  const [type, setType] = useState<DisruptionType>(original?.type ?? 'DELAY');
  const [message, setMessage] = useState(original?.message ?? '');
  const [scopeType, setScopeType] = useState<DisruptionScope>(original?.scopeType ?? 'LINE');
  const [lineId, setLineId] = useState(original?.lineId ?? '');
  const [selectedStopIds, setSelectedStopIds] = useState<string[]>(original?.stopIds ?? []);
  const [tripLineId, setTripLineId] = useState('');
  const [plannedTripId, setPlannedTripId] = useState('');
  const originalStart = localDateTime(original?.startTime);
  const originalEnd = localDateTime(original?.endTime);
  const [startTime, setStartTime] = useState(originalStart);
  const [endTime, setEndTime] = useState(originalEnd);
  const [error, setError] = useState('');

  const { data: lines } = useAllLines();
  const { data: stops } = useAllStops();
  const { data: tripSchedules } = useSchedulesByLineIdWithDetails(tripLineId || undefined);
  const retainedStops = (original?.stopIds ?? []).filter((id) => !stops?.some((stop) => stop.id === id));
  const { data: staffStops } = useQuery({
    queryKey: staffNetworkKeys.stops,
    queryFn: ({ signal }) => staffNetworkApi.listStops(token, signal),
    enabled: Boolean(token && scopeType === 'STOPS' && retainedStops.length),
  });
  const stopOptions = [
    ...(stops ?? []),
    ...retainedStops.map((id) => ({
      id,
      name: staffStops?.find((stop) => stop.id === id)?.name ?? id,
    })),
  ];
  const retainedLine = original?.lineId && !lines?.some((line) => line.id === original.lineId);
  const requiresStart = scopeType === 'PERIOD' || !!original?.startTime;
  const requiresEnd = scopeType === 'PERIOD' || !!original?.endTime;

  const allTrips = useMemo(() => {
    if (!tripSchedules) return [];
    return tripSchedules.flatMap((s) =>
      (s.plannedTrips ?? []).map((t) => ({
        id: t.id,
        label: `${s.name} — Trip ${t.tripNumber} (${t.direction})`,
      }))
    );
  }, [tripSchedules]);

  const toggleStop = (id: string) => {
    setSelectedStopIds((prev) =>
      prev.includes(id) ? prev.filter((s) => s !== id) : [...prev, id]
    );
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (isPending || isResolved) return;
    setError('');

    const text = message.trim();
    if (!text) {
      setError('Message is required.');
      return;
    }
    if (scopeType === 'STOPS' && !selectedStopIds.length) {
      setError('Select at least one stop.');
      return;
    }
    if ((requiresStart && !startTime) || (requiresEnd && !endTime)) {
      setError('Enter the required start and end times.');
      return;
    }
    const newStart = startTime && startTime !== originalStart ? new Date(startTime).toISOString() : undefined;
    const newEnd = endTime && endTime !== originalEnd ? new Date(endTime).toISOString() : undefined;
    const effectiveStart = newStart ?? original?.startTime ?? null;
    const effectiveEnd = newEnd ?? original?.endTime ?? null;
    if ((newStart || newEnd) && effectiveStart && effectiveEnd
      && Date.parse(effectiveEnd) <= Date.parse(effectiveStart)) {
      setError('End time must be after start time.');
      return;
    }

    try {
      if (original) {
        const changes: UpdateDisruptionRequest = {};
        if (message !== original.message && text !== original.message) changes.message = text;
        if (lineId && lineId !== original.lineId) changes.lineId = lineId;
        if (plannedTripId && plannedTripId !== original.plannedTripId) changes.plannedTripId = plannedTripId;
        const savedStops = original.stopIds ?? [];
        if (scopeType === 'STOPS' && (selectedStopIds.length !== savedStops.length
          || selectedStopIds.some((id) => !savedStops.includes(id)))) {
          changes.stopIds = selectedStopIds;
        }
        if (newStart) changes.startTime = newStart;
        if (newEnd) changes.endTime = newEnd;
        if (Object.keys(changes).length) {
          await updateMutation.mutateAsync({ id: original.id, dto: UpdateDisruptionRequestSchema.parse(changes) });
        }
      } else {
        await createMutation.mutateAsync({
          type,
          message: text,
          scopeType,
          lineId: scopeType === 'LINE' ? lineId : null,
          stopIds: scopeType === 'STOPS' ? selectedStopIds : null,
          plannedTripId: scopeType === 'TRIPS' ? plannedTripId : null,
          startTime: effectiveStart,
          endTime: effectiveEnd,
        });
      }
      navigate(returnTo);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not save the disruption.');
    }
  };

  return (
    <div className="max-w-2xl mx-auto px-4 py-8">
      <h1 className="text-2xl font-bold text-gray-900 mb-6">
        {original ? 'Edit Disruption' : 'New Disruption'}
      </h1>

      {error && (
        <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded text-red-700 text-sm" data-testid="form-error" role="alert">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 space-y-4">
        <fieldset disabled={isPending || isResolved} className="space-y-4">
          <div>
            <Label htmlFor="type">Type</Label>
            <select
              id="type"
              value={type}
              disabled={!!original}
              onChange={(e) => setType(e.target.value as DisruptionType)}
              className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
              data-testid="type-select"
            >
              <option value="DELAY">Delay</option>
              <option value="CANCELLATION">Cancellation</option>
              <option value="DIVERSION">Diversion</option>
              <option value="OTHER">Other</option>
            </select>
          </div>

          <div>
            <Label htmlFor="message">Message</Label>
            <textarea
              id="message"
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              required
              className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
              rows={3}
              data-testid="message-input"
            />
          </div>

          <div>
            <Label htmlFor="scopeType">Scope</Label>
            <select
              id="scopeType"
              value={scopeType}
              disabled={!!original}
              onChange={(e) => setScopeType(e.target.value as DisruptionScope)}
              className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
              data-testid="scope-select"
            >
              <option value="LINE">Complete Line</option>
              <option value="STOPS">Individual Stops</option>
              <option value="TRIPS">Particular Trips</option>
              <option value="PERIOD">Period of Operation</option>
            </select>
          </div>

          {scopeType === 'LINE' && (
            <div>
              <Label htmlFor="lineId">Line</Label>
              <select
                id="lineId"
                value={lineId}
                onChange={(e) => setLineId(e.target.value)}
                required
                className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
                data-testid="line-select"
              >
                <option value="">— Select a line —</option>
                {retainedLine && (
                  <option value={original.lineId ?? ''}>{original.lineName ?? original.lineId}</option>
                )}
                {(lines ?? []).map((l) => (
                  <option key={l.id} value={l.id}>{l.name}</option>
                ))}
              </select>
            </div>
          )}

          {scopeType === 'STOPS' && (
            <div>
              <Label>Stops ({selectedStopIds.length} selected)</Label>
              <div className="mt-1 max-h-48 overflow-y-auto rounded-md border border-gray-300 p-2 space-y-1" data-testid="stops-picker">
                {stopOptions.map((s) => (
                  <label key={s.id} className="flex items-center gap-2 text-sm hover:bg-gray-50 p-1 rounded cursor-pointer">
                    <input
                      type="checkbox"
                      checked={selectedStopIds.includes(s.id)}
                      onChange={() => toggleStop(s.id)}
                    />
                    {s.name}
                  </label>
                ))}
                {stopOptions.length === 0 && <p className="text-gray-500 text-sm p-2">No stops available.</p>}
              </div>
            </div>
          )}

          {scopeType === 'TRIPS' && (
            <>
              {original && <p className="text-sm text-gray-700">Current trip: {original.plannedTripLabel ?? original.plannedTripId}</p>}
              <div>
                <Label htmlFor="tripLineId">{original ? 'Line for replacement trip' : 'Line'}</Label>
                <select
                  id="tripLineId"
                  value={tripLineId}
                  onChange={(e) => { setTripLineId(e.target.value); setPlannedTripId(''); }}
                  required={!original}
                  className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
                  data-testid="trip-line-select"
                >
                  <option value="">{original ? 'Keep current trip' : '— Select a line —'}</option>
                  {(lines ?? []).map((l) => (
                    <option key={l.id} value={l.id}>{l.name}</option>
                  ))}
                </select>
              </div>
              {tripLineId && (
                <div>
                  <Label htmlFor="plannedTripId">Trip</Label>
                  <select
                    id="plannedTripId"
                    value={plannedTripId}
                    onChange={(e) => setPlannedTripId(e.target.value)}
                    required
                    className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
                    data-testid="trip-select"
                  >
                    <option value="">— Select a trip —</option>
                    {allTrips.map((t) => (
                      <option key={t.id} value={t.id}>{t.label}</option>
                    ))}
                  </select>
                  {allTrips.length === 0 && <p className="text-gray-500 text-sm mt-1">No trips found for this line.</p>}
                </div>
              )}
            </>
          )}

          <div className="grid grid-cols-2 gap-4">
            <div>
              <Label htmlFor="startTime">{requiresStart ? 'Start Time' : 'Start Time (optional)'}</Label>
              <Input
                id="startTime"
                type="datetime-local"
                value={startTime}
                required={requiresStart}
                onChange={(e) => setStartTime(e.target.value)}
                data-testid="start-time-input"
              />
            </div>
            <div>
              <Label htmlFor="endTime">{requiresEnd ? 'End Time' : 'End Time (optional)'}</Label>
              <Input
                id="endTime"
                type="datetime-local"
                value={endTime}
                required={requiresEnd}
                onChange={(e) => setEndTime(e.target.value)}
                data-testid="end-time-input"
              />
            </div>
          </div>
        </fieldset>

        <div className="flex gap-3 pt-4">
          <Button type="submit" disabled={isPending || isResolved} data-testid="submit-button">
            {isPending ? 'Saving…' : original ? 'Save changes' : 'Create Disruption'}
          </Button>
          <Button type="button" variant="outline" disabled={isPending} onClick={() => navigate(returnTo)}>
            Cancel
          </Button>
        </div>
      </form>
    </div>
  );
}
