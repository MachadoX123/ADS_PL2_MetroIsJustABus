import { useId, type FormEvent } from 'react';
import { Button } from '../../../components/ui/button';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import { DayOfWeekSchema, OperationalConditionSchema } from '../../../types/network';
import { NetworkErrorMessage } from '../network/NetworkFields';
import { useStaffNetworkMutation } from '../network/useStaffNetwork';
import { staffTimetableApi, type ScheduleFields, type StaffSchedule } from './staffTimetableApi';

interface ScheduleFormProps {
  lineId: string;
  token: string;
  schedule?: StaffSchedule;
  onCreated: (id: string) => void;
}

export function StaffScheduleForm({ lineId, token, schedule, onCreated }: ScheduleFormProps) {
  const id = useId();
  const save = useStaffNetworkMutation((fields: ScheduleFields) => schedule
    ? staffTimetableApi.updateSchedule(token, lineId, schedule.id, fields)
    : staffTimetableApi.createSchedule(token, lineId, fields));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    save.mutate({
      name: String(form.get('name') ?? '').trim(),
      dayOfWeek: DayOfWeekSchema.parse(form.get('dayOfWeek')),
      operationalCondition: OperationalConditionSchema.parse(form.get('operationalCondition')),
      isActive: form.has('isActive'),
    }, { onSuccess: (saved) => { if (!schedule) onCreated(saved.id); } });
  }

  return (
    <form onSubmit={submit} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">{schedule ? 'Schedule details' : 'New schedule'}</h2>
      <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
        <div className="space-y-2">
          <Label htmlFor={`${id}-name`}>Schedule name</Label>
          <Input id={`${id}-name`} name="name" required maxLength={255} defaultValue={schedule?.name} />
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <div className="space-y-2">
            <Label htmlFor={`${id}-day`}>Day of week</Label>
            <select id={`${id}-day`} name="dayOfWeek" defaultValue={schedule?.dayOfWeek ?? 'MONDAY'}
              className="block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm">
              {DayOfWeekSchema.options.map((day) => (
                <option key={day} value={day}>{day[0]}{day.slice(1).toLowerCase()}</option>
              ))}
            </select>
          </div>
          <div className="space-y-2">
            <Label htmlFor={`${id}-condition`}>Operational condition</Label>
            <select id={`${id}-condition`} name="operationalCondition"
              defaultValue={schedule?.operationalCondition ?? 'NORMAL'}
              className="block w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm">
              {OperationalConditionSchema.options.map((condition) => (
                <option key={condition} value={condition}>{condition[0]}{condition.slice(1).toLowerCase()}</option>
              ))}
            </select>
          </div>
        </div>
        <label className="flex items-center gap-2 text-sm font-medium text-gray-700">
          <input type="checkbox" name="isActive" defaultChecked={schedule?.isActive ?? true} />
          Active schedule
        </label>
        {save.error && <NetworkErrorMessage error={save.error} />}
        {save.isSuccess && <p role="status" className="text-sm text-green-700">Schedule saved.</p>}
        <Button type="submit">{save.isPending ? 'Saving…' : schedule ? 'Save schedule' : 'Create schedule'}</Button>
      </fieldset>
    </form>
  );
}
