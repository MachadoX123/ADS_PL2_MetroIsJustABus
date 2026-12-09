import { useId, useState, type FormEvent } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Button } from '../../../components/ui/button';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import { DirectionSchema, PlannedTripCapacityValueSchema } from '../../../types/network';
import { TripCapacityForm } from '../../network/TripCapacityForm';
import { NetworkErrorMessage } from '../network/NetworkFields';
import { OrderedStops } from '../network/OrderedStops';
import type { StaffStop } from '../network/staffNetworkApi';
import { staffNetworkKeys, useStaffNetworkMutation } from '../network/useStaffNetwork';
import { staffTimetableApi, type StaffTrip, type StopTime, type TripFields } from './staffTimetableApi';

interface TripFormProps {
  lineId: string;
  scheduleId: string;
  token: string;
  trip?: StaffTrip;
  stops: StaffStop[];
  routeStopIds: ReadonlySet<string>;
  onCreated: (id: string) => void;
}

export function StaffTripForm({ lineId, scheduleId, token, trip, stops, routeStopIds, onCreated }: TripFormProps) {
  const id = useId();
  const queryClient = useQueryClient();
  const [times, setTimes] = useState<StopTime[]>(() => trip?.stopTimes ?? []);
  const byStop = new Map(times.map((time) => [time.stopId, time]));
  const save = useStaffNetworkMutation((fields: TripFields & { capacity?: number; stopTimes: StopTime[] }) => {
    const { capacity, stopTimes, ...details } = fields;
    return trip
      ? staffTimetableApi.updateTrip(token, lineId, scheduleId, trip.id,
        { ...details, stopTimes: stopTimes.length ? stopTimes : undefined })
      : staffTimetableApi.createTrip(token, lineId, scheduleId,
        { ...details, stopTimes, capacity: PlannedTripCapacityValueSchema.parse(capacity) });
  });

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    save.mutate({
      tripNumber: String(data.get('tripNumber') ?? '').trim(),
      direction: DirectionSchema.parse(data.get('direction')),
      isActive: data.has('isActive'),
      capacity: trip ? undefined : Number(data.get('capacity')),
      stopTimes: times,
    }, {
      onSuccess: (saved) => {
        setTimes(saved.stopTimes);
        if (!trip) onCreated(saved.id);
      },
    });
  }

  const canSave = times.length > 0 || (trip && trip.stopTimes.length === 0);

  return (
    <section className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">{trip ? 'Planned trip details' : 'New planned trip'}</h2>
      <form onSubmit={submit}>
        <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-2">
              <Label htmlFor={`${id}-number`}>Trip number</Label>
              <Input id={`${id}-number`} name="tripNumber" required maxLength={50} defaultValue={trip?.tripNumber} />
            </div>
            <div className="space-y-2">
              <Label htmlFor={`${id}-direction`}>Direction</Label>
              <select id={`${id}-direction`} name="direction" defaultValue={trip?.direction ?? 'OUTBOUND'}
                className="block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm">
                {DirectionSchema.options.map((value) => (
                  <option key={value} value={value}>{value[0]}{value.slice(1).toLowerCase()}</option>
                ))}
              </select>
            </div>
          </div>
          {!trip && (
            <div className="space-y-2">
              <Label htmlFor={`${id}-capacity`}>Total capacity</Label>
              <Input id={`${id}-capacity`} name="capacity" type="number" step={1} min={1} max={2147483647}
                required className="max-w-40" />
            </div>
          )}
          <label className="flex items-center gap-2 text-sm font-medium text-gray-700">
            <input type="checkbox" name="isActive" defaultChecked={trip?.isActive ?? true} />
            Active trip
          </label>
          <OrderedStops
            stopIds={times.map((time) => time.stopId)}
            stops={stops}
            allowedStopIds={routeStopIds}
            onChange={(ids) => setTimes(ids.map((stopId) => byStop.get(stopId) ?? { stopId, expectedTime: '' }))}
            renderStopFields={(stopId, name) => (
              <Input type="time" step={1} required className="w-36" aria-label={`Passing time at ${name}`}
                value={byStop.get(stopId)?.expectedTime ?? ''}
                onChange={(event) => {
                  const expectedTime = event.target.value;
                  setTimes((current) => current.map((time) =>
                    time.stopId === stopId ? { stopId, expectedTime } : time));
                }} />
            )}
          />
          {save.error && <NetworkErrorMessage error={save.error} />}
          {save.isSuccess && <p role="status" className="text-sm text-green-700">Trip saved.</p>}
          <Button type="submit" disabled={!canSave}>
            {save.isPending ? 'Saving…' : trip ? 'Save trip' : 'Create trip'}
          </Button>
        </fieldset>
      </form>
      {trip && (
        <TripCapacityForm
          trip={trip}
          lineId={lineId}
          token={token}
          onSaved={() => { void queryClient.invalidateQueries({ queryKey: staffNetworkKeys.trips(lineId, scheduleId) }); }}
        />
      )}
    </section>
  );
}
