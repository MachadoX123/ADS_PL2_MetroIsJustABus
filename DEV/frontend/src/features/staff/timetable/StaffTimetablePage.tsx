import { useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { Label } from '../../../components/ui/label';
import { useAuthStore } from '../../auth/useAuthStore';
import { NetworkErrorMessage } from '../network/NetworkFields';
import { staffNetworkApi } from '../network/staffNetworkApi';
import { staffNetworkKeys } from '../network/useStaffNetwork';
import { StaffScheduleForm } from './StaffScheduleForm';
import { StaffTripForm } from './StaffTripForm';
import { staffTimetableApi } from './staffTimetableApi';

const selectClass = 'block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm';

export function StaffTimetablePage() {
  const token = useAuthStore((state) => state.token) ?? '';
  const [params, setParams] = useSearchParams();
  const lines = useQuery({
    queryKey: staffNetworkKeys.lines,
    queryFn: ({ signal }) => staffNetworkApi.listLines(token, signal),
  });
  const line = lines.data?.find((item) => item.id === params.get('lineId'));
  const lineId = line?.id ?? '';
  const schedules = useQuery({
    queryKey: staffNetworkKeys.schedules(lineId),
    queryFn: ({ signal }) => staffTimetableApi.listSchedules(token, lineId, signal),
    enabled: !!line,
  });
  const schedule = schedules.data?.find((item) => item.id === params.get('scheduleId'));
  const scheduleId = schedule?.id ?? '';
  const trips = useQuery({
    queryKey: staffNetworkKeys.trips(lineId, scheduleId),
    queryFn: ({ signal }) => staffTimetableApi.listTrips(token, lineId, scheduleId, signal),
    enabled: !!schedule,
  });
  const route = useQuery({
    queryKey: staffNetworkKeys.lineStops(lineId),
    queryFn: ({ signal }) => staffNetworkApi.listLineStops(token, lineId, signal),
    enabled: !!schedule,
  });
  const stops = useQuery({
    queryKey: staffNetworkKeys.stops,
    queryFn: ({ signal }) => staffNetworkApi.listStops(token, signal),
    enabled: !!schedule,
  });

  function select(nextLineId: string, nextScheduleId = '', nextTripId = '') {
    const next = new URLSearchParams();
    if (nextLineId) next.set('lineId', nextLineId);
    if (nextScheduleId) next.set('scheduleId', nextScheduleId);
    if (nextTripId) next.set('tripId', nextTripId);
    setParams(next, { replace: true });
  }

  const trip = trips.data?.find((item) => item.id === params.get('tripId'));
  const tripError = trips.error ?? route.error ?? stops.error;

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-5xl space-y-5">
        <header>
          <div className="flex flex-wrap gap-4 text-sm font-medium text-blue-700">
            <Link className="hover:underline" to="/staff">Staff dashboard</Link>
            <Link className="hover:underline" to="/staff/network">Network management</Link>
          </div>
          <h1 className="mt-2 text-2xl font-bold text-gray-900">Schedules and trips</h1>
        </header>
        {lines.isPending && <p role="status" className="text-sm text-gray-600">Loading lines…</p>}
        {lines.error && <NetworkErrorMessage error={lines.error} />}
        {lines.data && (
          <div className="grid gap-3 rounded-xl border border-gray-200 bg-white p-5 sm:grid-cols-2">
            <div className="space-y-2">
              <Label htmlFor="timetable-line">Line</Label>
              <select id="timetable-line" className={selectClass} value={lineId}
                onChange={(event) => select(event.target.value)}>
                <option value="">Choose a line</option>
                {lines.data.map((item) => (
                  <option key={item.id} value={item.id}>{item.name}{!item.isActive && ' (inactive)'}</option>
                ))}
              </select>
            </div>
            {line && schedules.data && (
              <div className="space-y-2">
                <Label htmlFor="timetable-schedule">Schedule</Label>
                <select id="timetable-schedule" className={selectClass} value={scheduleId}
                  onChange={(event) => select(lineId, event.target.value)}>
                  <option value="">New schedule</option>
                  {schedules.data.map((item) => (
                    <option key={item.id} value={item.id}>{item.name}{!item.isActive && ' (inactive)'}</option>
                  ))}
                </select>
              </div>
            )}
          </div>
        )}
        {line && schedules.isPending && <p role="status" className="text-sm text-gray-600">Loading schedules…</p>}
        {schedules.error && <NetworkErrorMessage error={schedules.error} />}
        {line && schedules.data && (
          <StaffScheduleForm
            key={`${lineId}:${scheduleId}`}
            lineId={lineId}
            token={token}
            schedule={schedule}
            onCreated={(id) => select(lineId, id)}
          />
        )}
        {schedule && tripError && <NetworkErrorMessage error={tripError} />}
        {schedule && !tripError && (trips.isPending || route.isPending || stops.isPending) && (
          <p role="status" className="text-sm text-gray-600">Loading planned trips and stops…</p>
        )}
        {schedule && trips.data && route.data && stops.data && (
          <>
            <div className="space-y-2">
              <Label htmlFor="timetable-trip">Planned trip</Label>
              <select id="timetable-trip" className={selectClass} value={trip?.id ?? ''}
                onChange={(event) => select(lineId, scheduleId, event.target.value)}>
                <option value="">New planned trip</option>
                {trips.data.map((item) => (
                  <option key={item.id} value={item.id}>{item.tripNumber}{!item.isActive && ' (inactive)'}</option>
                ))}
              </select>
            </div>
            <StaffTripForm
              key={`${scheduleId}:${trip?.id ?? ''}`}
              lineId={lineId}
              scheduleId={scheduleId}
              token={token}
              trip={trip}
              stops={stops.data}
              routeStopIds={new Set(route.data.map((item) => item.stopId))}
              onCreated={(id) => select(lineId, scheduleId, id)}
            />
          </>
        )}
      </div>
    </div>
  );
}
