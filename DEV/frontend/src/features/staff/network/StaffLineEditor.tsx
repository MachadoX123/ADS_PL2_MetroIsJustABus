import { useState, type FormEvent } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Button } from '../../../components/ui/button';
import { NetworkErrorMessage, NetworkFields } from './NetworkFields';
import { OrderedStops } from './OrderedStops';
import { readNetworkFields, staffNetworkApi, type LineFields, type StaffLine, type StaffStop } from './staffNetworkApi';
import { staffNetworkKeys, useStaffNetworkMutation } from './useStaffNetwork';

interface LineEditorProps {
  token: string;
  line?: StaffLine;
  stops: StaffStop[];
  onCreated: (id: string) => void;
}

export function StaffLineEditor({ token, line, stops, onCreated }: LineEditorProps) {
  if (!line) {
    return <CreateLineForm token={token} stops={stops} onCreated={onCreated} />;
  }

  return (
    <div className="space-y-4">
      <LineDetailsForm token={token} line={line} />
      <LineRouteForm token={token} line={line} stops={stops} />
    </div>
  );
}

function CreateLineForm({ token, stops, onCreated }: Omit<LineEditorProps, 'line'>) {
  const [stopIds, setStopIds] = useState<string[]>([]);
  const save = useStaffNetworkMutation((fields: LineFields) => staffNetworkApi.createLine(token, { ...fields, stopIds }));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    save.mutate(readNetworkFields(new FormData(event.currentTarget)), {
      onSuccess: (line) => onCreated(line.id),
    });
  }

  return (
    <form onSubmit={submit} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">New line</h2>
      <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
        <NetworkFields resource="line" />
        <OrderedStops stopIds={stopIds} stops={stops} onChange={setStopIds} />
        {save.error && <NetworkErrorMessage error={save.error} />}
        <Button type="submit">{save.isPending ? 'Saving…' : 'Create line'}</Button>
      </fieldset>
    </form>
  );
}

function LineDetailsForm({ token, line }: { token: string; line: StaffLine }) {
  const save = useStaffNetworkMutation((fields: LineFields) => staffNetworkApi.updateLine(token, line.id, fields));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    save.mutate(readNetworkFields(new FormData(event.currentTarget)));
  }

  return (
    <form onSubmit={submit} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">Line details</h2>
      <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
        <NetworkFields resource="line" value={line} />
        {save.error && <NetworkErrorMessage error={save.error} line={line} />}
        {save.isSuccess && <p role="status" className="text-sm text-green-700">Line saved.</p>}
        <Button type="submit">{save.isPending ? 'Saving…' : 'Save line'}</Button>
      </fieldset>
    </form>
  );
}

function LineRouteForm({ token, line, stops }: { token: string; line: StaffLine; stops: StaffStop[] }) {
  const [draft, setDraft] = useState<string[] | null>(null);
  const route = useQuery({
    queryKey: staffNetworkKeys.lineStops(line.id),
    queryFn: ({ signal }) => staffNetworkApi.listLineStops(token, line.id, signal),
  });
  const save = useStaffNetworkMutation((stopIds: string[]) => staffNetworkApi.replaceLineStops(token, line.id, stopIds));

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (draft) {
      save.mutate(draft, { onSuccess: () => setDraft(null) });
    }
  }

  return (
    <form onSubmit={submit} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 className="mb-4 text-lg font-semibold">Route order</h2>
      {route.isPending && <p role="status" className="text-sm text-gray-600">Loading route…</p>}
      {route.isError && <NetworkErrorMessage error={route.error} />}
      {route.data && (
        <fieldset disabled={save.isPending} className="min-w-0 space-y-4">
          <OrderedStops
            stopIds={draft ?? route.data.map((stop) => stop.stopId)}
            stops={stops}
            onChange={(stopIds) => {
              setDraft(stopIds);
              save.reset();
            }}
          />
          {save.error && <NetworkErrorMessage error={save.error} line={line} />}
          {save.isSuccess && <p role="status" className="text-sm text-green-700">Route saved.</p>}
          <Button type="submit" disabled={!draft}>{save.isPending ? 'Saving…' : 'Save route'}</Button>
        </fieldset>
      )}
    </form>
  );
}
