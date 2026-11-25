import React from 'react';
import { Alert, AlertDescription } from '../../../components/ui/alert';

export interface ToastMessage { text: string; variant: 'default' | 'destructive' | 'success' }

interface TicketingToastProps {
  message: ToastMessage | null;
  onDismiss: () => void;
}

// Reuses the shared Alert visual system instead of introducing a new UI dependency.
export function TicketingToast({ message, onDismiss }: TicketingToastProps) {
  if (!message) return null;
  return (
    <div className="fixed bottom-4 right-4 left-4 sm:left-auto sm:w-96 z-50" data-testid="ticketing-toast">
      <Alert variant={message.variant} className="shadow-sm">
        <div className="flex items-start justify-between gap-3">
          <AlertDescription className="mt-0">{message.text}</AlertDescription>
          <button type="button" onClick={onDismiss} aria-label="Dismiss notification" className="text-sm font-medium hover:underline">Close</button>
        </div>
      </Alert>
    </div>
  );
}
