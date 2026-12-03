import React, { useId, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Alert, AlertDescription } from '../../components/ui/alert';
import { Button } from '../../components/ui/button';
import { Input } from '../../components/ui/input';
import { Label } from '../../components/ui/label';
import {
  PlannedTripCapacityValueSchema,
  type DailyOccurrence,
  type PlannedTrip,
  type Schedule,
  type TripOccupancySummary,
} from '../../types/network';
import { useAuthStore } from '../auth/useAuthStore';
import { ActiveDisruptionsBanner } from '../disruption/ActiveDisruptionsBanner';
import { OperationalStateBadge } from '../disruption/OperationalStateBadge';
import { useSchedulesByLineIdWithDetails, useTripOccupancy, useUpdatePlannedTripCapacity } from './useSchedulesApi';

const lisbonDateFormat = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Europe/Lisbon',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
});

interface LineSchedulesProps {
  lineId?: string;
  lineName?: string;
}

export function LineSchedules({ lineId, lineName }: LineSchedulesProps) {
  const { lineId: routeLineId } = useParams<{ lineId?: string }>();
  const actualLineId = lineId || routeLineId || '';
  const { data: schedules, isLoading, isError, error } = useSchedulesByLineIdWithDetails(actualLineId);
  const staffUser = useAuthStore((state) => state.isAuthenticated && state.user?.role === 'staff' ? state.user : null);
  const token = useAuthStore((state) => state.token);
  const staff = staffUser && token ? { id: staffUser.id, token } : null;
  const [selectedDate, setSelectedDate] = useState('');
  const dateFieldId = useId();
  const today = lisbonDateFormat.format(new Date());
  const serviceDate = selectedDate && (staff || selectedDate >= today) ? selectedDate : today;
  const occupancy = useTripOccupancy(actualLineId, serviceDate, staff);
  const tripOccupancy = new Map(
    (occupancy.isError ? [] : occupancy.data?.trips ?? []).map((summary) => [summary.plannedTripId, summary]),
  );

  if (isLoading) {
    return (
      <div className="min-h-[calc(100vh-4rem)] flex items-center justify-center p-4">
        <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200">
          <p className="text-gray-600">Loading schedules...</p>
        </div>
      </div>
    );
  }

  if (isError) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Line Details
            </Link>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-red-50 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">⚠️</span>
            </div>
            <h2 className="text-xl font-bold text-red-600 mb-4">Error Loading Schedules</h2>
            <p className="text-gray-600">{error?.message || 'An unexpected error occurred while loading schedules.'}</p>
          </div>
        </div>
      </div>
    );
  }

  if (!schedules || schedules.length === 0) {
    return (
      <div className="min-h-[calc(100vh-4rem)] p-6">
        <div className="max-w-4xl mx-auto">
          <nav className="mb-6">
            <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
              <span>←</span> Back to Line Details
            </Link>
          </nav>
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center">
            <div className="w-16 h-16 bg-gray-100 rounded-full flex items-center justify-center mx-auto mb-6">
              <span className="text-3xl">📅</span>
            </div>
            <h2 className="text-xl font-bold text-gray-900 mb-4">No Schedules Available</h2>
            <p className="text-gray-600">
              {lineName ? `Line "${lineName}" has no schedules configured.` : 'No schedules available for this line.'}
            </p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] p-6">
      <div className="max-w-6xl mx-auto">
        <nav className="mb-6">
          <Link to={`/lines/${actualLineId}`} className="text-blue-600 hover:text-blue-700 flex items-center gap-2">
            <span>←</span> Back to Line Details
          </Link>
        </nav>

        <ActiveDisruptionsBanner />

        <div className="bg-white rounded-xl shadow-sm border border-gray-200 overflow-hidden">
          <div className="p-6">
            <h1 className="text-3xl font-bold text-gray-900 mb-2">
              Schedules for {lineName || `this line`}
            </h1>
            <div className="my-6 flex flex-wrap items-end gap-3">
              <div>
                <Label htmlFor={dateFieldId}>Service date</Label>
                <Input
                  id={dateFieldId}
                  className="mt-1"
                  type="date"
                  value={serviceDate}
                  min={staff ? '0001-01-01' : today}
                  max="9999-12-31"
                  onChange={(event) => {
                    if (event.currentTarget.validity.valid) setSelectedDate(event.currentTarget.value);
                  }}
                />
              </div>
              <Button
                type="button"
                variant="outline"
                disabled={occupancy.isFetching}
                onClick={() => void occupancy.refetch()}
              >
                {occupancy.isFetching ? 'Refreshing occupancy…' : 'Refresh occupancy'}
              </Button>
            </div>
            {occupancy.isError && (
              <Alert variant="destructive" className="mb-6">
                <AlertDescription>Occupancy could not be loaded. Use Refresh occupancy to try again.</AlertDescription>
              </Alert>
            )}

            <div className="space-y-6">
              {schedules.map((schedule) => (
                <ScheduleCard
                  key={schedule.id}
                  schedule={schedule}
                  staffToken={staff?.token ?? null}
                  tripOccupancy={tripOccupancy}
                  showUnavailable={!occupancy.isFetching && !occupancy.isError}
                />
              ))}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function ScheduleCard({ schedule, staffToken, tripOccupancy, showUnavailable }: {
  schedule: Schedule;
  staffToken: string | null;
  tripOccupancy: Map<string, TripOccupancySummary>;
  showUnavailable: boolean;
}) {
  return (
    <div className="p-6 bg-gray-50 rounded-xl border border-gray-100">
      <div className="flex items-center justify-between mb-4">
        <div className="flex-1">
          <div className="flex items-center gap-3">
            <h2 className="text-xl font-bold text-gray-900">{schedule.name}</h2>
            {schedule.operationalState && schedule.operationalState !== 'NORMAL' && (
              <OperationalStateBadge state={schedule.operationalState} />
            )}
          </div>
          <div className="flex items-center gap-4 mt-2">
            <span className="px-3 py-1 bg-blue-100 text-blue-800 text-sm rounded-full">
              {schedule.dayOfWeek}
            </span>
            <span className="px-3 py-1 bg-purple-100 text-purple-800 text-sm rounded-full">
              {schedule.operationalCondition}
            </span>
            {!schedule.isActive && (
              <span className="px-3 py-1 bg-gray-100 text-gray-600 text-sm rounded-full">
                Inactive
              </span>
            )}
          </div>
        </div>
      </div>

      <div className="mt-6">
        <h3 className="text-lg font-semibold text-gray-900 mb-4">Planned Trips</h3>
        
        {schedule.plannedTrips && schedule.plannedTrips.length > 0 ? (
          <div className="space-y-3">
            {schedule.plannedTrips.map((trip) => (
              <PlannedTripCard
                key={trip.id}
                trip={trip}
                lineId={schedule.lineId}
                staffToken={staffToken}
                summary={tripOccupancy.get(trip.id)}
                showUnavailable={showUnavailable}
              />
            ))}
          </div>
        ) : (
          <p className="text-gray-500">No planned trips for this schedule.</p>
        )}
      </div>
    </div>
  );
}

function PlannedTripCard({ trip, lineId, staffToken, summary, showUnavailable }: {
  trip: PlannedTrip;
  lineId: string;
  staffToken: string | null;
  summary?: TripOccupancySummary;
  showUnavailable: boolean;
}) {
  const capacity = summary ? summary.capacity : trip.capacity;
  const exactOccupancy = staffToken ? summary?.occupancy : null;
  const availableSeats = summary?.availableSeats;

  return (
    <article className="p-4 bg-white rounded-lg border border-gray-200">
      <div className="flex items-center justify-between">
        <div className="flex-1">
          <div className="flex items-center gap-3">
            <h4 className="font-semibold text-gray-900">
              Trip #{trip.tripNumber} ({trip.direction})
            </h4>
            {trip.operationalState && trip.operationalState !== 'NORMAL' && (
              <OperationalStateBadge state={trip.operationalState} />
            )}
          </div>
          <p className="text-sm text-gray-500">
            {capacity ? `Capacity: ${capacity} ${capacity === 1 ? 'passenger' : 'passengers'}` : 'Capacity not configured'}
          </p>
          {exactOccupancy != null && (
            <p className="text-sm text-gray-600">Accepted validations: {exactOccupancy}</p>
          )}
          {availableSeats != null && (
            <p className="text-sm text-gray-600">Available seats: {availableSeats}</p>
          )}
          {summary?.full && <p className="text-sm font-semibold text-red-700">Full</p>}
          {showUnavailable && exactOccupancy == null && availableSeats == null && (
            <p className="text-sm text-gray-500">Occupancy unavailable for this date.</p>
          )}
        </div>
        
        {trip.dailyOccurrences && trip.dailyOccurrences.length > 0 && (
          <div className="ml-6">
            <span className="text-sm text-gray-500">
              Stops: {trip.dailyOccurrences.length} | Duration: {calculateDuration(trip.dailyOccurrences)}
            </span>
          </div>
        )}
      </div>

      {staffToken && <TripCapacityForm trip={trip} lineId={lineId} token={staffToken} />}

      {trip.dailyOccurrences && trip.dailyOccurrences.length > 0 && (
        <div className="mt-4 pt-4 border-t border-gray-100">
          <h5 className="text-sm font-medium text-gray-700 mb-2">Stop Times</h5>
          <div className="grid grid-cols-2 gap-2 text-sm">
            {trip.dailyOccurrences.slice(0, 5).map((occurrence) => (
              <div key={occurrence.sequenceNumber} className="flex items-center gap-2">
                <span className="w-2 h-2 bg-blue-600 rounded-full"></span>
                <span className="text-gray-600">{occurrence.stopName}</span>
                <span className="text-gray-900 font-medium">{occurrence.expectedTime}</span>
                {occurrence.operationalState && occurrence.operationalState !== 'NORMAL' && (
                  <OperationalStateBadge state={occurrence.operationalState} />
                )}
              </div>
            ))}
            {trip.dailyOccurrences.length > 5 && (
              <p className="text-xs text-gray-500 mt-1">
                +{trip.dailyOccurrences.length - 5} more stops
              </p>
            )}
          </div>
        </div>
      )}
    </article>
  );
}

function TripCapacityForm({ trip, lineId, token }: { trip: PlannedTrip; lineId: string; token: string }) {
  const fieldId = useId();
  const [draft, setDraft] = useState<string | null>(null);
  const [validationError, setValidationError] = useState(false);
  const updateCapacity = useUpdatePlannedTripCapacity(lineId);
  const error = validationError
    ? 'Enter a whole number between 1 and 2147483647.'
    : updateCapacity.error?.message;

  function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (updateCapacity.isPending) return;

    const parsed = PlannedTripCapacityValueSchema.safeParse(Number(draft ?? trip.capacity));
    if (!parsed.success) {
      setValidationError(true);
      return;
    }

    updateCapacity.mutate({
      plannedTripId: trip.id,
      scheduleId: trip.scheduleId,
      token,
      capacity: parsed.data,
    }, {
      onSuccess: () => setDraft(null),
    });
  }

  return (
    <form noValidate onSubmit={handleSubmit} className="mt-4 border-t border-gray-100 pt-4">
      <Label htmlFor={fieldId}>Total capacity</Label>
      <div className="mt-1 flex flex-wrap items-center gap-2">
        <Input
          id={fieldId}
          className="w-28"
          type="number"
          step={1}
          min={1}
          max={2147483647}
          value={draft ?? (trip.capacity > 0 ? trip.capacity : '')}
          disabled={updateCapacity.isPending}
          aria-invalid={validationError}
          onChange={(event) => {
            setDraft(event.target.value);
            setValidationError(false);
            updateCapacity.reset();
          }}
        />
        <Button type="submit" disabled={updateCapacity.isPending}>
          {updateCapacity.isPending ? 'Saving…' : 'Save capacity'}
        </Button>
      </div>
      {error && (
        <Alert variant="destructive" className="mt-2">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}
      {updateCapacity.isSuccess && (
        <p role="status" className="mt-2 text-sm text-green-700">Capacity saved.</p>
      )}
    </form>
  );
}

function calculateDuration(dailyOccurrences: DailyOccurrence[]): string {
  if (dailyOccurrences.length < 2) return 'N/A';
  
  const firstTime = dailyOccurrences[0].expectedTime;
  const lastTime = dailyOccurrences[dailyOccurrences.length - 1].expectedTime;
  
  // Simple duration calculation (would need proper time parsing in real implementation)
  return `${firstTime} - ${lastTime}`;
}
