import { z } from 'zod';

// Mirrors the existing Ticketing Java response records (DEC-TKP-03).
export const TicketTypeSchema = z.object({
  id: z.string().uuid(),
  code: z.string(),
  name: z.string(),
  price: z.string(),
  currency: z.string(),
  journeyLimit: z.number().int().nullable(),
  validityPolicy: z.string().nullable(),
});
export const TicketCatalogueSchema = z.array(TicketTypeSchema);
export type TicketType = z.infer<typeof TicketTypeSchema>;

export const PurchaseResponseSchema = z.object({
  purchaseId: z.string().uuid(),
  purchaseStatus: z.string(),
  ticketId: z.string().uuid().nullable(),
  ticketState: z.string().nullable(),
  amount: z.string(),
  currency: z.string(),
});
export type PurchaseResponse = z.infer<typeof PurchaseResponseSchema>;
export type PurchaseResult = PurchaseResponse & { httpStatus: number };

export const TicketSummarySchema = z.object({
  ticketId: z.string().uuid(),
  ticketTypeId: z.string().uuid(),
  ticketTypeName: z.string(),
  state: z.string(),
  remainingJourneys: z.number().int().nullable(),
  firstValidatedAt: z.string().nullable(),
  expiresAt: z.string().nullable(),
});
export const MyTicketsSchema = z.array(TicketSummarySchema);
export type TicketSummary = z.infer<typeof TicketSummarySchema>;
