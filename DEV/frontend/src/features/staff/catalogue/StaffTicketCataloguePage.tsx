import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Alert, AlertDescription } from '../../../components/ui/alert';
import { Button } from '../../../components/ui/button';
import { useAuthStore } from '../../auth/useAuthStore';
import { TicketingToast, type ToastMessage } from '../../ticketing/components/TicketingToast';
import { getStaffTicketCatalogue } from '../../ticketing/ticketingApi';
import { StaffTicketTypeForm } from './StaffTicketTypeForm';

export function StaffTicketCataloguePage() {
  const token = useAuthStore((state) => state.token) ?? '';
  const userId = useAuthStore((state) => state.user?.id);
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const queryKey = ['ticketing', 'staff-catalogue', userId] as const;
  const catalogue = useQuery({
    queryKey,
    queryFn: ({ signal }) => getStaffTicketCatalogue(token, signal),
  });

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-8 sm:px-6 lg:px-8">
      <div className="mx-auto max-w-5xl space-y-5">
        <header>
          <Link className="text-sm font-medium text-blue-700 hover:underline" to="/staff">Staff dashboard</Link>
          <h1 className="mt-2 text-2xl font-bold text-gray-900">Ticket catalogue management</h1>
        </header>
        {catalogue.isPending && <p role="status" className="text-sm text-gray-600">Loading ticket types…</p>}
        {catalogue.error && (
          <div className="space-y-2">
            <Alert variant="destructive"><AlertDescription>{catalogue.error.message}</AlertDescription></Alert>
            <Button variant="outline" onClick={() => void catalogue.refetch()}>Try again</Button>
          </div>
        )}
        {catalogue.data?.length === 0 && <p className="text-sm text-gray-600">No ticket types are configured.</p>}
        <div className="grid gap-4 md:grid-cols-2">
          {catalogue.data?.map((type) => (
            <StaffTicketTypeForm key={type.id} type={type} token={token} queryKey={queryKey} onFeedback={setToast} />
          ))}
        </div>
      </div>
      <TicketingToast message={toast} onDismiss={() => setToast(null)} />
    </div>
  );
}
