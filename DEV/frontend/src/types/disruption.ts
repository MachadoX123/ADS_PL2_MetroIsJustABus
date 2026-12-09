import { z } from 'zod';

// Disruption Type enum (RF-007)
export const DisruptionTypeSchema = z.enum(['DELAY', 'CANCELLATION', 'DIVERSION', 'OTHER']);
export type DisruptionType = z.infer<typeof DisruptionTypeSchema>;

// Disruption Scope enum (RF-008)
export const DisruptionScopeSchema = z.enum(['LINE', 'STOPS', 'TRIPS', 'PERIOD']);
export type DisruptionScope = z.infer<typeof DisruptionScopeSchema>;

// Disruption Status enum (RF-009)
export const DisruptionStatusSchema = z.enum(['ACTIVE', 'RESOLVED']);
export type DisruptionStatus = z.infer<typeof DisruptionStatusSchema>;

// Disruption History Event Type enum (RF-055, RF-056)
export const DisruptionHistoryEventTypeSchema = z.enum(['CREATED', 'UPDATED', 'RESOLVED', 'BASELINE']);
export type DisruptionHistoryEventType = z.infer<typeof DisruptionHistoryEventTypeSchema>;

// Immutable disruption revision snapshot (RF-055, RF-056)
export const DisruptionHistoryEntrySchema = z.object({
  id: z.string().uuid(),
  disruptionId: z.string().uuid(),
  version: z.number().int().min(1),
  eventType: DisruptionHistoryEventTypeSchema,
  type: DisruptionTypeSchema,
  message: z.string(),
  scopeType: DisruptionScopeSchema,
  lineId: z.string().uuid().nullable(),
  lineName: z.string().nullable(),
  stopIds: z.array(z.string().uuid()).nullable(),
  plannedTripId: z.string().uuid().nullable(),
  plannedTripLabel: z.string().nullable(),
  startTime: z.string().nullable(),
  endTime: z.string().nullable(),
  status: DisruptionStatusSchema,
  resolvedAt: z.string().nullable(),
  changedBy: z.string().uuid().nullable(),
  changedAt: z.string(),
});
export type DisruptionHistoryEntry = z.infer<typeof DisruptionHistoryEntrySchema>;

// Operational State enum (RF-011, RF-013)
export const OperationalStateSchema = z.enum(['NORMAL', 'DELAYED', 'CANCELLED', 'DIVERTED']);
export type OperationalState = z.infer<typeof OperationalStateSchema>;

// Disruption response schema
export const DisruptionSchema = z.object({
  id: z.string().uuid(),
  type: DisruptionTypeSchema,
  message: z.string(),
  scopeType: DisruptionScopeSchema,
  lineId: z.string().uuid().nullable(),
  lineName: z.string().nullable(),
  stopIds: z.array(z.string().uuid()).nullable(),
  stopNames: z.array(z.string()).nullable(),
  plannedTripId: z.string().uuid().nullable(),
  plannedTripLabel: z.string().nullable(),
  startTime: z.string().nullable(),
  endTime: z.string().nullable(),
  status: DisruptionStatusSchema,
  resolvedAt: z.string().nullable(),
  createdBy: z.string().uuid(),
  createdAt: z.string(),
  updatedAt: z.string(),
});
export type Disruption = z.infer<typeof DisruptionSchema>;

// Create disruption request
export const CreateDisruptionRequestSchema = z.object({
  type: DisruptionTypeSchema,
  message: z.string().min(1, 'Message is required'),
  scopeType: DisruptionScopeSchema,
  lineId: z.string().uuid().nullable().optional(),
  stopIds: z.array(z.string().uuid()).nullable().optional(),
  plannedTripId: z.string().uuid().nullable().optional(),
  startTime: z.string().nullable().optional(),
  endTime: z.string().nullable().optional(),
});
export type CreateDisruptionRequest = z.infer<typeof CreateDisruptionRequestSchema>;

// Update disruption request
export const UpdateDisruptionRequestSchema = z.object({
  message: z.string().trim().min(1, 'Message is required').optional(),
  lineId: z.string().uuid().optional(),
  stopIds: z.array(z.string().uuid()).min(1, 'Select at least one stop').optional(),
  plannedTripId: z.string().uuid().optional(),
  startTime: z.string().nullable().optional(),
  endTime: z.string().nullable().optional(),
});
export type UpdateDisruptionRequest = z.infer<typeof UpdateDisruptionRequestSchema>;
