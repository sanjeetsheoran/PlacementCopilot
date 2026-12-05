import { z } from 'zod';

export const customGoalSchema = z.object({
  title: z
    .string()
    .trim()
    .min(2, 'Goal title must be at least 2 characters')
    .max(255, 'Goal title must not exceed 255 characters'),
  targetMinutes: z
    .string()
    .optional()
    .refine(
      (val) => !val || val.trim() === '' || (Number(val) >= 1 && Number(val) <= 1440),
      'Target minutes must be between 1 and 1440'
    ),
});

export type CustomGoalFormValues = z.infer<typeof customGoalSchema>;

export const manualSessionSchema = z.object({
  durationMinutes: z.coerce
    .number()
    .int('Duration must be a whole number')
    .min(1, 'Duration must be at least 1 minute')
    .max(1440, 'Duration must not exceed 1440 minutes'),
  sessionDate: z.string().optional(),
  topicId: z.string().optional(),
  notes: z.string().max(4000, 'Notes must not exceed 4000 characters').optional(),
});

export type ManualSessionFormValues = z.infer<typeof manualSessionSchema>;
