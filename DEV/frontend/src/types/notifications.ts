import { z } from 'zod';

export const TargetTypeSchema = z.enum(['LINE', 'STOP', 'TRIP', 'OCCURRENCE']);
export type TargetType = z.infer<typeof TargetTypeSchema>;

export const SubscriptionSchema = z.object({
  id: z.string().uuid(),
  passengerId: z.string().uuid(),
  targetType: TargetTypeSchema,
  targetId: z.string().uuid(),
  occurrenceDate: z.string().nullable().optional(),
  active: z.boolean(),
  createdAt: z.string(),
});
export type Subscription = z.infer<typeof SubscriptionSchema>;

export const CreateSubscriptionRequestSchema = z.object({
  targetType: TargetTypeSchema,
  targetId: z.string().uuid(),
  occurrenceDate: z.string().optional(),
});
export type CreateSubscriptionRequest = z.infer<typeof CreateSubscriptionRequestSchema>;

export const NotificationPreferencesSchema = z.object({
  passengerId: z.string().uuid(),
  channels: z.array(z.string()),
  eventTypes: z.array(z.string()),
});
export type NotificationPreferences = z.infer<typeof NotificationPreferencesSchema>;

export const UpdatePreferencesRequestSchema = z.object({
  channels: z.array(z.string()),
  eventTypes: z.array(z.string()),
});
export type UpdatePreferencesRequest = z.infer<typeof UpdatePreferencesRequestSchema>;

export const NotificationSchema = z.object({
  id: z.string().uuid(),
  eventId: z.string().uuid(),
  eventType: z.string(),
  channel: z.string(),
  title: z.string(),
  body: z.string(),
  readAt: z.string().nullable(),
  createdAt: z.string(),
});
export type Notification = z.infer<typeof NotificationSchema>;
