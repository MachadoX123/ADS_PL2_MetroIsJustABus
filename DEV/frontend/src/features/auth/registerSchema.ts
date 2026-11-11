import { z } from 'zod';

export const registerFormSchema = z.object({
  email: z
    .string()
    .min(1, 'Email is required')
    .email('Invalid email address format')
    .trim(),
  password: z
    .string()
    .min(1, 'Password is required')
    .min(8, 'Password must be at least 8 characters long')
    .max(128, 'Password must not exceed 128 characters'),
  name: z
    .string()
    .max(100, 'Name must not exceed 100 characters')
    .optional()
    .or(z.literal('')),
});

export type RegisterFormData = z.infer<typeof registerFormSchema>;
