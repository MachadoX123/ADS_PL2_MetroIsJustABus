import React from 'react';
import { Link } from 'react-router-dom';
import { Alert, AlertDescription } from '../components/ui/alert';
import { Button } from '../components/ui/button';
import { TicketCard } from '../features/ticketing/components/TicketCard';
import { useMyTickets } from '../features/ticketing/ticketingHooks';

export function MyTickets() {
  const tickets = useMyTickets();
  return (
    <div className="min-h-[calc(100vh-4rem)] bg-gray-50 px-4 py-12 sm:px-6 lg:px-8">
      <div className="max-w-3xl mx-auto space-y-6">
        <div className="text-center space-y-2">
          <h1 className="text-2xl font-bold tracking-tight text-gray-900">My Tickets</h1>
          <p className="text-sm text-gray-600">Your purchased transit tickets and passes.</p>
        </div>
        {tickets.isPending && <p role="status" className="text-center text-sm text-gray-600">Loading your tickets...</p>}
        {tickets.isError && (
          <div className="max-w-md mx-auto space-y-3">
            <Alert variant="destructive"><AlertDescription>Unable to load your tickets. Please try again.</AlertDescription></Alert>
            <Button variant="outline" onClick={() => void tickets.refetch()}>Try again</Button>
          </div>
        )}
        {tickets.isSuccess && tickets.data.length === 0 && (
          <div className="bg-white p-8 rounded-xl shadow-sm border border-gray-200 text-center space-y-4">
            <p className="text-sm text-gray-600">You don't have any tickets yet.</p>
            <Link to="/tickets/catalogue" className="text-sm text-blue-600 hover:underline font-medium">Browse ticket catalogue</Link>
          </div>
        )}
        {tickets.isSuccess && tickets.data.length > 0 && (
          <div className="space-y-4">
            {tickets.data.map((ticket) => <TicketCard key={ticket.ticketId} ticket={ticket} />)}
          </div>
        )}
      </div>
    </div>
  );
}
