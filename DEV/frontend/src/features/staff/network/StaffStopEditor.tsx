import { useId, type FormEvent } from 'react';
import { Button } from '../../../components/ui/button';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import { NetworkErrorMessage, NetworkFields } from './NetworkFields';
import { readNetworkFields, staffNetworkApi, type StaffStop, type StopFields } from './staffNetworkApi';
import { useStaffNetworkMutation } from './useStaffNetwork';

interface StopEditorProps {
  token: string;
  stop?: StaffStop;
  onCreated: (id: string) => void;
}

export function StaffStopEditor({ token, stop, onCreated }: StopEditorProps) {
  const id = useId();
  const save = useStaffNetworkMutation((fields: StopFields) => stop
    ? staffNetworkApi.updateStop(token, stop.id, fields)
    : staffNetworkApi.createStop(token, fields));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    save.mutate({
      ...readNetworkFields(form),
      latitude: Number(form.get('latitude')),
      longitude: Number(form.get('longitude')),
    }, {
      onSuccess: (saved) => {
        if (!stop) {
          onCreated(saved.id);
        }
      },
    });
  }

  return (
    <form onSubmit={submit} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">{stop ? 'Stop details' : 'New stop'}</h2>
      <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
        <NetworkFields resource="stop" value={stop} />
        <div className="grid gap-3 sm:grid-cols-2">
          <div className="space-y-2">
            <Label htmlFor={`${id}-latitude`}>Latitude</Label>
            <Input id={`${id}-latitude`} name="latitude" type="number" step="any"
              required min={-90} max={90} defaultValue={stop?.latitude} />
          </div>
          <div className="space-y-2">
            <Label htmlFor={`${id}-longitude`}>Longitude</Label>
            <Input id={`${id}-longitude`} name="longitude" type="number" step="any"
              required min={-180} max={180} defaultValue={stop?.longitude} />
          </div>
        </div>
        {save.error && <NetworkErrorMessage error={save.error} />}
        {save.isSuccess && <p role="status" className="text-sm text-green-700">Stop saved.</p>}
        <Button type="submit" disabled={save.isPending}>
          {save.isPending ? 'Saving…' : stop ? 'Save stop' : 'Create stop'}
        </Button>
      </fieldset>
    </form>
  );
}
