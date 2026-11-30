import React, { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { useCreateDisruption } from './useDisruptionsApi';
import { useAllLines } from '../network/useLinesApi';
import { useAllStops } from '../network/useStopsApi';
import { useSchedulesByLineIdWithDetails } from '../network/useSchedulesApi';
import { Button } from '../../components/ui/button';
import { Input } from '../../components/ui/input';
import { Label } from '../../components/ui/label';
import type { DisruptionType, DisruptionScope } from '../../types/disruption';

export function DisruptionForm() {
  const navigate = useNavigate();
  const createMutation = useCreateDisruption();

  const [type, setType] = useState<DisruptionType>('DELAY');
  const [message, setMessage] = useState('');
  const [scopeType, setScopeType] = useState<DisruptionScope>('LINE');
  const [lineId, setLineId] = useState('');
  const [selectedStopIds, setSelectedStopIds] = useState<string[]>([]);
  const [tripLineId, setTripLineId] = useState('');
  const [plannedTripId, setPlannedTripId] = useState('');
  const [startTime, setStartTime] = useState('');
  const [endTime, setEndTime] = useState('');
  const [error, setError] = useState('');

  const { data: lines } = useAllLines();
  const { data: stops } = useAllStops();
  const { data: tripSchedules } = useSchedulesByLineIdWithDetails(tripLineId || undefined);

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
    setError('');

    const dto: Record<string, unknown> = {
      type,
      message,
      scopeType,
      lineId: scopeType === 'LINE' && lineId ? lineId : null,
      stopIds: scopeType === 'STOPS' && selectedStopIds.length > 0 ? selectedStopIds : null,
      plannedTripId: scopeType === 'TRIPS' && plannedTripId ? plannedTripId : null,
      startTime: startTime ? new Date(startTime).toISOString() : null,
      endTime: endTime ? new Date(endTime).toISOString() : null,
    };

    try {
      await createMutation.mutateAsync(dto as never);
      navigate('/staff/disruptions');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create disruption');
    }
  };

  return (
    <div className="max-w-2xl mx-auto px-4 py-8">
      <h1 className="text-2xl font-bold text-gray-900 mb-6">New Disruption</h1>

      {error && (
        <div className="mb-4 p-3 bg-red-50 border border-red-200 rounded text-red-700 text-sm" data-testid="form-error">
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 space-y-4">
        <div>
          <Label htmlFor="type">Type</Label>
          <select
            id="type"
            value={type}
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
              {(stops ?? []).map((s) => (
                <label key={s.id} className="flex items-center gap-2 text-sm hover:bg-gray-50 p-1 rounded cursor-pointer">
                  <input
                    type="checkbox"
                    checked={selectedStopIds.includes(s.id)}
                    onChange={() => toggleStop(s.id)}
                  />
                  {s.name}
                </label>
              ))}
              {(!stops || stops.length === 0) && <p className="text-gray-500 text-sm p-2">No stops available.</p>}
            </div>
          </div>
        )}

        {scopeType === 'TRIPS' && (
          <>
            <div>
              <Label htmlFor="tripLineId">Line</Label>
              <select
                id="tripLineId"
                value={tripLineId}
                onChange={(e) => { setTripLineId(e.target.value); setPlannedTripId(''); }}
                required
                className="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm"
                data-testid="trip-line-select"
              >
                <option value="">— Select a line —</option>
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
            <Label htmlFor="startTime">Start Time (optional)</Label>
            <Input
              id="startTime"
              type="datetime-local"
              value={startTime}
              onChange={(e) => setStartTime(e.target.value)}
              data-testid="start-time-input"
            />
          </div>
          <div>
            <Label htmlFor="endTime">End Time (optional)</Label>
            <Input
              id="endTime"
              type="datetime-local"
              value={endTime}
              onChange={(e) => setEndTime(e.target.value)}
              data-testid="end-time-input"
            />
          </div>
        </div>

        <div className="flex gap-3 pt-4">
          <Button type="submit" disabled={createMutation.isPending} data-testid="submit-button">
            {createMutation.isPending ? 'Creating...' : 'Create Disruption'}
          </Button>
          <Button type="button" variant="outline" onClick={() => navigate('/staff/disruptions')}>
            Cancel
          </Button>
        </div>
      </form>
    </div>
  );
}
