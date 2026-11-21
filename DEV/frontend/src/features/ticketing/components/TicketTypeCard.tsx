import React from 'react';
import { Button } from '../../../components/ui/button';
import { formatFare, formatValidityPolicy } from '../presentation';
import type { TicketType } from '../ticketingSchemas';

interface TicketTypeCardProps {
  type: TicketType;
  onSelect: (id: string) => void;
}

export function TicketTypeCard({ type, onSelect }: TicketTypeCardProps) {
  return (
    <article className="bg-white p-6 rounded-xl shadow-sm border border-gray-200 flex flex-col space-y-4">
      <div className="space-y-1">
        <h2 className="text-lg font-bold text-gray-900">{type.name}</h2>
        <p className="text-xs text-gray-500">{type.code}</p>
      </div>
      <p className="text-2xl font-bold text-gray-900">{formatFare(type.price, type.currency)}</p>
      <div className="text-sm text-gray-600 space-y-1 flex-1">
        {type.journeyLimit !== null && <p>{type.journeyLimit} {type.journeyLimit === 1 ? 'journey' : 'journeys'}</p>}
        {type.validityPolicy && <p>{formatValidityPolicy(type.validityPolicy)}</p>}
      </div>
      <Button className="w-full" onClick={() => onSelect(type.id)} aria-label={`Buy ${type.name}`}>
        Buy ticket
      </Button>
    </article>
  );
}
