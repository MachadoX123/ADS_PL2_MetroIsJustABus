export function formatFare(amount: string, currency: string): string {
  const parsed = Number(amount);
  if (!Number.isFinite(parsed)) return `${amount} ${currency}`;
  try {
    return new Intl.NumberFormat('en-GB', { style: 'currency', currency }).format(parsed);
  } catch {
    return `${amount} ${currency}`;
  }
}

/** Human-facing description for an explicitly known validity policy. */
export function formatValidityPolicy(policy: string): string {
  return policy === 'FIRST_ACCEPTED_VALIDATION'
    ? 'Validity starts on first validation'
    : policy;
}

export function formatTicketState(state: string): string {
  return ({
    COMPRADO: 'Purchased', ATIVO: 'Active', ESGOTADO: 'Used up',
    EXPIRADO: 'Expired', CANCELADO: 'Cancelled',
  } as Record<string, string>)[state] ?? state;
}

export function formatDate(iso: string | null): string {
  if (!iso) return 'Not yet set';
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? iso : date.toLocaleString('en-GB', {
    dateStyle: 'medium', timeStyle: 'short',
  });
}
