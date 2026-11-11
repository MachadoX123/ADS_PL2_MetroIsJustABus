import { z } from 'zod';

export const UserSummarySchema = z.object({
  id: z.string().uuid(),
  email: z.string().email(),
  name: z.string().nullable().optional(),
  role: z.string(),
  createdAt: z.string(),
});
export type UserSummary = z.infer<typeof UserSummarySchema>;

export const RegisterRequestSchema = z.object({
  email: z.string().trim().email(),
  password: z.string().min(8).max(128),
  name: z.string().max(100).optional(),
});
export type RegisterRequest = z.infer<typeof RegisterRequestSchema>;

export const RegisterResponseSchema = z.object({
  user: UserSummarySchema,
  token: z.string(),
});
export type RegisterResponse = z.infer<typeof RegisterResponseSchema>;

export const ApiErrorDetailsSchema = z.object({
  code: z.string(),
  message: z.string(),
});
export type ApiErrorDetails = z.infer<typeof ApiErrorDetailsSchema>;

export const ApiErrorResponseSchema = z.object({
  error: ApiErrorDetailsSchema,
});
export type ApiErrorResponse = z.infer<typeof ApiErrorResponseSchema>;
