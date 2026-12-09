import { useState, type FormEvent } from 'react';
import { useMutation, useQueryClient, type QueryKey } from '@tanstack/react-query';
import { Button } from '../../../components/ui/button';
import { Input } from '../../../components/ui/input';
import { Label } from '../../../components/ui/label';
import type { ToastMessage } from '../../ticketing/components/TicketingToast';
import { updateStaffTicketType } from '../../ticketing/ticketingApi';
import { ticketCatalogueKey } from '../../ticketing/ticketingHooks';
import { StaffTicketTypeFieldsSchema, type StaffTicketType, type StaffTicketTypeFields } from '../../ticketing/ticketingSchemas';

type Changes = Partial<StaffTicketTypeFields>;
type FieldErrors = Partial<Record<keyof Changes, string[]>>;
const changesSchema = StaffTicketTypeFieldsSchema.partial();

interface StaffTicketTypeFormProps {
  type: StaffTicketType;
  token: string;
  queryKey: QueryKey;
  onFeedback: (message: ToastMessage) => void;
}

export function StaffTicketTypeForm({ type, token, queryKey, onFeedback }: StaffTicketTypeFormProps) {
  const queryClient = useQueryClient();
  const [draft, setDraft] = useState<Changes>({});
  const [errors, setErrors] = useState<FieldErrors>({});

  const changes = {
    name: draft.name === type.name ? undefined : draft.name,
    price: draft.price === type.price ? undefined : draft.price,
    available: draft.available === type.available ? undefined : draft.available,
  };
  const dirty = Object.values(changes).some((value) => value !== undefined);
  const mutation = useMutation({
    mutationFn: (fields: Changes) => updateStaffTicketType(token, type.id, fields),
    onSuccess: async (saved) => {
      await queryClient.cancelQueries({ queryKey, exact: true });
      queryClient.setQueryData<StaffTicketType[]>(queryKey, (types) =>
        types?.map((item) => item.id === saved.id ? saved : item));
      setDraft({});
      onFeedback({ text: 'Ticket type saved.', variant: 'success' });
      void queryClient.invalidateQueries({ queryKey: ticketCatalogueKey });
    },
    onError: (error) => onFeedback({ text: error.message, variant: 'destructive' }),
  });

  function change<Field extends keyof Changes>(field: Field, value: Changes[Field]) {
    setDraft((current) => ({ ...current, [field]: value }));
    setErrors((current) => ({ ...current, [field]: undefined }));
  }

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!dirty || mutation.isPending) return;
    const parsed = changesSchema.safeParse(changes);
    if (!parsed.success) {
      setErrors(parsed.error.flatten().fieldErrors);
      return;
    }
    mutation.mutate(parsed.data);
  }

  const nameId = `ticket-name-${type.id}`;
  const priceId = `ticket-price-${type.id}`;
  const headingId = `ticket-type-${type.id}`;

  return (
    <section aria-labelledby={headingId} className="rounded-xl border border-gray-200 bg-white p-5">
      <h2 id={headingId} className="mb-4 text-lg font-semibold text-gray-900">{type.name}</h2>
      <form onSubmit={save} noValidate>
        <fieldset disabled={mutation.isPending} className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor={nameId}>Ticket name</Label>
            <Input id={nameId} value={draft.name ?? type.name}
              onChange={(event) => change('name', event.target.value)}
              aria-invalid={Boolean(errors.name)} aria-describedby={errors.name ? `${nameId}-error` : undefined} />
            {errors.name && <p id={`${nameId}-error`} role="alert" className="text-sm text-red-700">{errors.name[0]}</p>}
          </div>
          <div className="space-y-2">
            <Label htmlFor={priceId}>Price ({type.currency})</Label>
            <Input id={priceId} inputMode="decimal" value={draft.price ?? type.price}
              onChange={(event) => change('price', event.target.value)}
              aria-invalid={Boolean(errors.price)} aria-describedby={errors.price ? `${priceId}-error` : undefined} />
            {errors.price && <p id={`${priceId}-error`} role="alert" className="text-sm text-red-700">{errors.price[0]}</p>}
          </div>
          <label className="flex items-center gap-2 text-sm text-gray-900">
            <input type="checkbox" className="size-4 accent-blue-700" checked={draft.available ?? type.available}
              onChange={(event) => change('available', event.target.checked)} />
            Available for purchase
          </label>
          <Button type="submit" disabled={!dirty || mutation.isPending}>
            {mutation.isPending ? 'Saving…' : 'Save changes'}
          </Button>
        </fieldset>
      </form>
    </section>
  );
}
