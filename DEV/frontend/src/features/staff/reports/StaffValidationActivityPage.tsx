import { useState, type FormEvent } from 'react';
import { skipToken, useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Alert, AlertDescription } from '../../../components/ui/alert';
import { Button } from '../../../components/ui/button';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import { useAuthStore } from '../../auth/useAuthStore';
import { getStaffTicketCatalogue, getValidationActivity } from '../../ticketing/ticketingApi';
import { staffNetworkApi } from '../network/staffNetworkApi';
import { staffNetworkKeys } from '../network/useStaffNetwork';
import { staffTimetableApi } from '../timetable/staffTimetableApi';
import { defaultReportDates, LISBON_TIME_ZONE, reportPeriod } from './reportDates';

const dateTimeFormat = new Intl.DateTimeFormat('en-GB', {
  dateStyle: 'medium',
  timeStyle: 'medium',
  timeZone: LISBON_TIME_ZONE,
});
const selectClass = 'block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm';

export function StaffValidationActivityPage() {
  const token = useAuthStore((state) => state.token) ?? '';
  const userId = useAuthStore((state) => state.user?.id);
  const [draft, setDraft] = useState(() => ({
    ...defaultReportDates(), lineId: '', plannedTripId: '', ticketTypeId: '',
  }));
  const [applied, setApplied] = useState(draft);
  const [page, setPage] = useState(0);
  const [dateError, setDateError] = useState('');
  const period = reportPeriod(applied.fromDate, applied.toDate);

  const lines = useQuery({
    queryKey: staffNetworkKeys.lines,
    queryFn: token ? ({ signal }) => staffNetworkApi.listLines(token, signal) : skipToken,
  });
  const trips = useQuery({
    queryKey: staffNetworkKeys.lineTrips(draft.lineId),
    queryFn: token && draft.lineId
      ? ({ signal }) => staffTimetableApi.listLineTrips(token, draft.lineId, signal) : skipToken,
  });
  const catalogue = useQuery({
    queryKey: ['ticketing', 'staff-catalogue', userId],
    queryFn: token ? ({ signal }) => getStaffTicketCatalogue(token, signal) : skipToken,
  });
  const report = useQuery({
    queryKey: ['ticketing', 'validation-activity', userId, applied, page],
    queryFn: token && period ? ({ signal }) => getValidationActivity(token, {
      ...period, lineId: applied.lineId, plannedTripId: applied.plannedTripId, ticketTypeId: applied.ticketTypeId, page,
    }, signal) : skipToken,
    retry: false,
  });

  const filterErrors = [lines, trips, catalogue].filter((query) => query.isError);
  const tripLabels = new Map((draft.lineId === applied.lineId ? trips.data ?? [] : [])
    .map((trip) => [trip.id, trip.label]));
  const totalPages = report.data ? Math.ceil(report.data.totalValidations / report.data.size) : 0;

  function applyFilters(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!reportPeriod(draft.fromDate, draft.toDate)) {
      setDateError('Choose a valid date range with the start on or before the end.');
      return;
    }
    setDateError('');
    setApplied(draft);
    setPage(0);
  }

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-5xl space-y-5">
        <header>
          <Link className="text-sm font-medium text-blue-700 hover:underline" to="/staff">Staff dashboard</Link>
          <h1 className="mt-2 text-2xl font-bold text-gray-900">Validation Activity</h1>
        </header>

        <form onSubmit={applyFilters} noValidate className="space-y-4 rounded-xl border border-gray-200 bg-white p-5">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div className="space-y-1">
              <Label htmlFor="validation-from">From date</Label>
              <Input id="validation-from" type="date" required value={draft.fromDate} aria-invalid={!!dateError}
                onChange={(event) => {
                  setDateError('');
                  setDraft((current) => ({ ...current, fromDate: event.target.value }));
                }} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="validation-to">To date</Label>
              <Input id="validation-to" type="date" required value={draft.toDate} aria-invalid={!!dateError}
                onChange={(event) => {
                  setDateError('');
                  setDraft((current) => ({ ...current, toDate: event.target.value }));
                }} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="validation-line">Line</Label>
              <select id="validation-line" className={selectClass} value={draft.lineId}
                onChange={(event) => setDraft((current) => ({
                  ...current, lineId: event.target.value, plannedTripId: '',
                }))}>
                <option value="">All lines</option>
                {lines.data?.map((line) => (
                  <option key={line.id} value={line.id}>{line.name}{!line.isActive && ' (inactive)'}</option>
                ))}
              </select>
            </div>
            <div className="space-y-1">
              <Label htmlFor="validation-trip">Planned trip</Label>
              <select id="validation-trip" className={selectClass} value={draft.plannedTripId}
                disabled={!draft.lineId || !trips.data}
                onChange={(event) => setDraft((current) => ({ ...current, plannedTripId: event.target.value }))}>
                <option value="">{draft.lineId ? 'All trips on this line' : 'Choose a line to filter by trip'}</option>
                {trips.data?.map((trip) => (
                  <option key={trip.id} value={trip.id}>{trip.label}{!trip.isActive && ' (inactive)'}</option>
                ))}
              </select>
            </div>
            <div className="space-y-1">
              <Label htmlFor="validation-ticket-type">Ticket type</Label>
              <select id="validation-ticket-type" className={selectClass} value={draft.ticketTypeId}
                onChange={(event) => setDraft((current) => ({ ...current, ticketTypeId: event.target.value }))}>
                <option value="">All ticket types</option>
                {catalogue.data?.map((type) => <option key={type.id} value={type.id}>{type.name}</option>)}
              </select>
            </div>
          </div>
          {draft.lineId && trips.isFetching && <p role="status" className="text-sm text-gray-600">Loading trips…</p>}
          {dateError && <p role="alert" className="text-sm text-red-700">{dateError}</p>}
          {filterErrors.length > 0 && (
            <div className="space-y-2">
              <Alert variant="destructive"><AlertDescription>Some filter options could not be loaded.</AlertDescription></Alert>
              <Button type="button" variant="outline" onClick={() => {
                void Promise.all(filterErrors.map((query) => query.refetch()));
              }}>Retry filters</Button>
            </div>
          )}
          <Button type="submit">Apply filters</Button>
        </form>

        {report.isPending && <p role="status" className="text-sm text-gray-600">Loading validation activity…</p>}
        {report.error && (
          <div className="space-y-2">
            <Alert variant="destructive"><AlertDescription>{report.error.message}</AlertDescription></Alert>
            <Button variant="outline" onClick={() => void report.refetch()}>Retry report</Button>
          </div>
        )}
        {report.data && (
          <section aria-label="Validation results" className="space-y-4">
            <dl className="grid gap-3 sm:grid-cols-2">
              <div className="rounded-xl border border-gray-200 bg-white p-4">
                <dt className="text-sm text-gray-600">Accepted validations</dt>
                <dd className="text-2xl font-semibold text-gray-900">{report.data.totalValidations.toLocaleString('en-GB')}</dd>
              </div>
              <div className="rounded-xl border border-gray-200 bg-white p-4">
                <dt className="text-sm text-gray-600">Distinct tickets</dt>
                <dd className="text-2xl font-semibold text-gray-900">{report.data.distinctTickets.toLocaleString('en-GB')}</dd>
              </div>
            </dl>
            {report.data.items.length === 0 ? (
              <p className="rounded-xl border border-gray-200 bg-white p-4 text-sm text-gray-600">
                {totalPages ? 'No validations on this page.' : 'No accepted validations match these filters.'}
              </p>
            ) : (
              <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white">
                <table className="w-full text-left text-sm">
                  <thead className="bg-gray-50 text-gray-700">
                    <tr>
                      <th scope="col" className="whitespace-nowrap px-4 py-3">Validated at (Lisbon)</th>
                      <th scope="col" className="whitespace-nowrap px-4 py-3">Service date</th>
                      <th scope="col" className="px-4 py-3">Planned trip</th>
                      <th scope="col" className="px-4 py-3">Ticket type</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-200">
                    {report.data.items.map((row) => (
                      <tr key={row.validationId}>
                        <td className="whitespace-nowrap px-4 py-3">
                          <time dateTime={row.validatedAt}>{dateTimeFormat.format(new Date(row.validatedAt))}</time>
                        </td>
                        <td className="whitespace-nowrap px-4 py-3">
                          <time dateTime={row.serviceDate}>{row.serviceDate}</time>
                        </td>
                        <td className="px-4 py-3">{tripLabels.get(row.plannedTripId) ?? row.plannedTripId}</td>
                        <td className="px-4 py-3">{row.ticketTypeName}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {totalPages > 1 && (
              <nav aria-label="Validation report pagination" className="flex items-center justify-between gap-3">
                <Button variant="outline" disabled={page === 0} onClick={() => setPage((current) => current - 1)}>
                  Previous page
                </Button>
                <span className="text-sm text-gray-700">Page {page + 1} of {totalPages}</span>
                <Button variant="outline" disabled={page + 1 >= totalPages} onClick={() => setPage((current) => current + 1)}>
                  Next page
                </Button>
              </nav>
            )}
          </section>
        )}
      </div>
    </div>
  );
}
