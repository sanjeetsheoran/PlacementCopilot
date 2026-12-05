import { z } from 'zod';

export const jdMatchSchema = z.object({
  targetRole: z.string().max(150, 'Target role must not exceed 150 characters').optional(),
  companyName: z.string().max(150, 'Company name must not exceed 150 characters').optional(),
  jobDescriptionText: z
    .string()
    .trim()
    .min(50, 'Job description must be at least 50 characters')
    .max(15000, 'Job description must not exceed 15000 characters'),
});

export type JdMatchFormValues = z.infer<typeof jdMatchSchema>;
