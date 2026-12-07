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

export const StaffTicketTypeSchema = TicketTypeSchema.extend({ available: z.boolean() });
export type StaffTicketType = z.infer<typeof StaffTicketTypeSchema>;

export const StaffTicketTypeFieldsSchema = z.object({
  name: z.string().trim().min(1, 'Enter a ticket name.').max(255, 'Use at most 255 characters.'),
  price: z.string().trim()
    .regex(/^[0-9]{1,8}(\.[0-9]{1,2})?$/, 'Enter a price with up to two decimal places and eight whole digits.')
    .refine((value) => /[1-9]/.test(value), 'The price must be greater than zero.'),
  available: z.boolean(),
});
export type StaffTicketTypeFields = z.infer<typeof StaffTicketTypeFieldsSchema>;

export const ValidationActivitySchema = z.object({
  items: z.array(z.object({
    validationId: z.string().uuid(),
    validatedAt: z.string().datetime({ offset: true }),
    plannedTripId: z.string().uuid(),
    serviceDate: z.string().date(),
    ticketTypeId: z.string().uuid(),
    ticketTypeCode: z.string(),
    ticketTypeName: z.string(),
  })),
  page: z.number().int().nonnegative(),
  size: z.number().int().min(1).max(100),
  totalValidations: z.number().int().nonnegative(),
  distinctTickets: z.number().int().nonnegative(),
});
export type ValidationActivity = z.infer<typeof ValidationActivitySchema>;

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
