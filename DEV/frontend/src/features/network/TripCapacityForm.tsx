import { useId, useState, type FormEvent } from 'react';
import { Alert, AlertDescription } from '../../components/ui/alert';
import { Button } from '../../components/ui/button';
import { Input } from '../../components/ui/input';
import { Label } from '../../components/ui/label';
import { PlannedTripCapacityValueSchema, type PlannedTrip } from '../../types/network';
import { useUpdatePlannedTripCapacity } from './useSchedulesApi';

interface TripCapacityFormProps {
  trip: Pick<PlannedTrip, 'id' | 'scheduleId' | 'capacity'>;
  lineId: string;
  token: string;
  onSaved?: () => void;
}

export function TripCapacityForm({ trip, lineId, token, onSaved }: TripCapacityFormProps) {
  const fieldId = useId();
  const [draft, setDraft] = useState<string | null>(null);
  const [validationError, setValidationError] = useState(false);
  const updateCapacity = useUpdatePlannedTripCapacity(lineId);
  const error = validationError
    ? 'Enter a whole number between 1 and 2147483647.'
    : updateCapacity.error?.message;

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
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
      onSuccess: () => {
        setDraft(null);
        onSaved?.();
      },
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
