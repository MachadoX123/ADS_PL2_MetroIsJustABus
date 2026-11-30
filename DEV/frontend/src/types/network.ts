import { z } from 'zod';

// Day of Week enum
export const DayOfWeekSchema = z.enum([
  'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'
]);
export type DayOfWeek = z.infer<typeof DayOfWeekSchema>;

// Operational Condition enum
export const OperationalConditionSchema = z.enum([
  'NORMAL', 'WEEKEND', 'HOLIDAY', 'SPECIAL'
]);
export type OperationalCondition = z.infer<typeof OperationalConditionSchema>;

// Direction enum
export const DirectionSchema = z.enum(['OUTBOUND', 'INBOUND', 'CIRCULAR']);
export type Direction = z.infer<typeof DirectionSchema>;

// Stop related schemas
export const StopSummarySchema = z.object({
  id: z.string().uuid(),
  name: z.string(),
  latitude: z.number(),
  longitude: z.number(),
  description: z.string().nullable().optional(),
  operationalState: z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']).default('NORMAL'),
  createdAt: z.string(),
  updatedAt: z.string(),
});
export type StopSummary = z.infer<typeof StopSummarySchema>;

export const StopSchema = z.object({
  ...StopSummarySchema.shape,
  lineIds: z.array(z.string().uuid()),
});
export type Stop = z.infer<typeof StopSchema>;

// Line Stop schema
export const LineStopSchema = z.object({
  stopId: z.string().uuid(),
  stopName: z.string(),
  sequenceNumber: z.number().int().nonnegative(),
});
export type LineStop = z.infer<typeof LineStopSchema>;

// Line related schemas
export const LineSummarySchema = z.object({
  id: z.string().uuid(),
  name: z.string(),
  description: z.string().nullable().optional(),
  isActive: z.boolean(),
  operationalState: z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']).default('NORMAL'),
  createdAt: z.string(),
  updatedAt: z.string(),
});
export type LineSummary = z.infer<typeof LineSummarySchema>;

export const LineSchema = z.object({
  ...LineSummarySchema.shape,
  stops: z.array(LineStopSchema),
});
export type Line = z.infer<typeof LineSchema>;

// Daily Occurrence schema (RF-006: Schedule -> Planned Trip -> Daily Occurrence)
// Includes operationalState computed from active disruptions (RF-013)
export const DailyOccurrenceSchema = z.object({
  stopId: z.string().uuid(),
  stopName: z.string(),
  expectedTime: z.string(), // HH:mm:ss format
  sequenceNumber: z.number().int().nonnegative(),
  operationalState: z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']).default('NORMAL'),
});
export type DailyOccurrence = z.infer<typeof DailyOccurrenceSchema>;

// Planned Trip schema
export const PlannedTripSummarySchema = z.object({
  id: z.string().uuid(),
  scheduleId: z.string().uuid(),
  tripNumber: z.string(),
  capacity: z.number().int().nonnegative(),
  direction: DirectionSchema,
  createdAt: z.string(),
  updatedAt: z.string(),
});
export type PlannedTripSummary = z.infer<typeof PlannedTripSummarySchema>;

export const PlannedTripSchema = z.object({
  ...PlannedTripSummarySchema.shape,
  dailyOccurrences: z.array(DailyOccurrenceSchema),
  operationalState: z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']).default('NORMAL'),
});
export type PlannedTrip = z.infer<typeof PlannedTripSchema>;

export const PlannedTripCapacityValueSchema = z.number().int().min(1).max(2147483647);

export const PlannedTripCapacityResponseSchema = z.object({
  plannedTripId: z.string().uuid(),
  capacity: PlannedTripCapacityValueSchema,
});

const PublicTripOccupancySchema = z.object({
  plannedTripId: z.string().uuid(),
  capacity: PlannedTripCapacityValueSchema.nullable(),
  availableSeats: z.number().int().nonnegative().nullable(),
  full: z.boolean().nullable(),
});

export const PublicTripOccupancyResponseSchema = z.object({
  serviceDate: z.string(),
  trips: z.array(PublicTripOccupancySchema),
});

export const StaffTripOccupancyResponseSchema = PublicTripOccupancyResponseSchema.extend({
  trips: z.array(PublicTripOccupancySchema.extend({
    occupancy: z.number().int().nonnegative().nullable(),
  })),
});

export type TripOccupancySummary = z.infer<typeof PublicTripOccupancySchema> & { occupancy?: number | null };
export interface TripOccupancyResponse {
  serviceDate: string;
  trips: TripOccupancySummary[];
}

// Schedule schema
export const ScheduleSummarySchema = z.object({
  id: z.string().uuid(),
  lineId: z.string().uuid(),
  lineName: z.string(),
  name: z.string(),
  dayOfWeek: DayOfWeekSchema,
  operationalCondition: OperationalConditionSchema,
  isActive: z.boolean(),
  operationalState: z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']).default('NORMAL'),
  createdAt: z.string(),
  updatedAt: z.string(),
});
export type ScheduleSummary = z.infer<typeof ScheduleSummarySchema>;

export const ScheduleSchema = z.object({
  ...ScheduleSummarySchema.shape,
  plannedTrips: z.array(PlannedTripSchema),
});
export type Schedule = z.infer<typeof ScheduleSchema>;

// API Error schemas (re-exported for convenience)
export const ApiErrorDetailsSchema = z.object({
  code: z.string(),
  message: z.string(),
});
export type ApiErrorDetails = z.infer<typeof ApiErrorDetailsSchema>;

export const ApiErrorResponseSchema = z.object({
  error: ApiErrorDetailsSchema,
});
export type ApiErrorResponse = z.infer<typeof ApiErrorResponseSchema>;
