// Preserve one idempotency key per passenger + ticket type + current purchase intent.
// Kept in sessionStorage so a browser refresh after a lost HTTP response reuses it.
// Only a new explicit purchase intent is allowed to generate a different key.
function storageKey(passengerId: string, ticketTypeId: string): string {
  return `mjb-purchase-intent:${passengerId}:${ticketTypeId}`;
}

function newKey(): string {
  if (typeof globalThis.crypto.randomUUID === 'function') return globalThis.crypto.randomUUID();
  const random = globalThis.crypto.getRandomValues(new Uint8Array(16));
  random[6] = (random[6] & 0x0f) | 0x40;
  random[8] = (random[8] & 0x3f) | 0x80;
  const h = Array.from(random, (v) => v.toString(16).padStart(2, '0')).join('');
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

export function getOrCreatePurchaseIntent(passengerId: string, ticketTypeId: string): string {
  const key = storageKey(passengerId, ticketTypeId);
  const existing = getPurchaseIntent(passengerId, ticketTypeId);
  if (existing) return existing;
  const created = newKey();
  sessionStorage.setItem(key, created);
  return created;
}

export function getPurchaseIntent(passengerId: string, ticketTypeId: string): string | null {
  return sessionStorage.getItem(storageKey(passengerId, ticketTypeId));
}

export function clearPurchaseIntent(passengerId: string, ticketTypeId: string): void {
  sessionStorage.removeItem(storageKey(passengerId, ticketTypeId));
}
