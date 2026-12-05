import { useId } from 'react';
import { Link } from 'react-router-dom';
import { Alert, AlertDescription } from '../../../components/ui/alert';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import { StaffApiError } from '../staffApi';
import { StaffNetworkApiError, type StaffLine } from './staffNetworkApi';

export function NetworkFields({ resource, value }: { resource: 'line' | 'stop'; value?: StaffLine }) {
  const id = useId();
  const label = resource === 'line' ? 'Line' : 'Stop';
  return (
    <>
      <div className="space-y-2">
        <Label htmlFor={`${id}-name`}>{label} name</Label>
        <Input id={`${id}-name`} name="name" required maxLength={255} defaultValue={value?.name} />
      </div>
      <div className="space-y-2">
        <Label htmlFor={`${id}-description`}>{label} description</Label>
        <textarea
          id={`${id}-description`}
          name="description"
          rows={2}
          defaultValue={value?.description ?? ''}
          className="block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm"
        />
      </div>
      <label className="flex items-center gap-2 text-sm font-medium text-gray-700">
        <input type="checkbox" name="isActive" defaultChecked={value?.isActive ?? true} />
        Active {resource}
      </label>
    </>
  );
}

export function NetworkErrorMessage({ error, line }: { error: Error; line?: StaffLine }) {
  const affected = error instanceof StaffNetworkApiError ? error.conflictingTrips : [];
  return (
    <>
      <Alert variant="destructive">
        <AlertDescription>
          {error instanceof StaffApiError ? error.message : 'Unable to reach the network API. Try again.'}
        </AlertDescription>
      </Alert>
      {affected.length > 0 && (
        <ul aria-label="Affected trips" className="list-disc space-y-1 pl-5 text-sm">
          {affected.map((trip) => (
            <li key={trip.id}>
              {line ? (
                <Link
                  className="text-blue-700 underline"
                  target="_blank"
                  rel="noopener noreferrer"
                  title="Open the trip editor in a new tab"
                  to={`/staff/schedules?${new URLSearchParams({
                    lineId: line.id, scheduleId: trip.scheduleId, tripId: trip.id,
                  })}`}
                >
                  Trip {trip.tripNumber}
                </Link>
              ) : `Trip ${trip.tripNumber}`}
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
