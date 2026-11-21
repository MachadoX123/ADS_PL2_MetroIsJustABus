import React from 'react';
import { useNavigate } from 'react-router-dom';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { TicketTypeCard } from '../features/ticketing/components/TicketTypeCard';
import { useTicketCatalogue } from '../features/ticketing/ticketingHooks';

export function TicketCatalogue() {
  const navigate = useNavigate();
  const catalogue = useTicketCatalogue();

  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-12 sm:px-6 lg:px-8">
      <div className="max-w-5xl mx-auto space-y-6">
        <div className="text-center space-y-2">
          <h1 className="text-2xl font-bold tracking-tight text-gray-900">Ticket Catalogue</h1>
          <p className="text-sm text-gray-600">Choose the transit ticket that suits your journey.</p>
        </div>
        {catalogue.isPending && <p role="status" className="text-center text-sm text-gray-600">Loading ticket types...</p>}
        {catalogue.isError && (
          <div className="max-w-md mx-auto space-y-3">
            <Alert variant="destructive"><AlertDescription>Unable to load ticket types. Please try again.</AlertDescription></Alert>
            <Button variant="outline" onClick={() => void catalogue.refetch()}>Try again</Button>
          </div>
        )}
        {catalogue.isSuccess && catalogue.data.length === 0 && (
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center max-w-md mx-auto">
            <p className="text-sm text-gray-600">No ticket types are available yet.</p>
          </div>
        )}
        {catalogue.isSuccess && catalogue.data.length > 0 && (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {catalogue.data.map((type) => (
              <TicketTypeCard key={type.id} type={type} onSelect={(id) => navigate(`/tickets/checkout/${id}`)} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
