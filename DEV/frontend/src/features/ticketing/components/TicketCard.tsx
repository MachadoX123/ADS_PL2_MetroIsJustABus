import React from 'react';
import { formatDate, formatTicketState } from '../presentation';
import type { TicketSummary } from '../ticketingSchemas';

interface TicketCardProps { ticket: TicketSummary }

export function TicketCard({ ticket }: TicketCardProps) {
  return (
    <article className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 space-y-3" data-testid="passenger-ticket">
      <div className="flex flex-wrap gap-3 justify-between items-start">
        <h2 className="text-lg font-bold text-gray-900">{ticket.ticketTypeName}</h2>
        <span className="text-sm font-medium text-gray-700 bg-gray-100 rounded-md px-3 py-1">
          {formatTicketState(ticket.state)}
        </span>
      </div>
      <div className="text-sm text-gray-600 space-y-1">
        <p>Ticket ID: <span className="font-mono text-xs break-all">{ticket.ticketId}</span></p>
        {ticket.remainingJourneys !== null && <p>Remaining journeys: {ticket.remainingJourneys}</p>}
        <p>First validation: {formatDate(ticket.firstValidatedAt)}</p>
        <p>Expires: {formatDate(ticket.expiresAt)}</p>
      </div>
    </article>
  );
}
