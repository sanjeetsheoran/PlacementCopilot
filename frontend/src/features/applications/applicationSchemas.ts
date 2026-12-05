import { z } from 'zod';
import type { ApplicationStage } from '@/types/api';

export const APPLICATION_STAGES: ApplicationStage[] = [
  'WISHLIST',
  'APPLIED',
  'ONLINE_ASSESSMENT',
  'INTERVIEW',
  'OFFER',
  'REJECTED',
];

export const APPLICATION_STAGE_LABELS: Record<ApplicationStage, string> = {
  WISHLIST: 'Wishlist',
  APPLIED: 'Applied',
  ONLINE_ASSESSMENT: 'Online Assessment',
  INTERVIEW: 'Interview',
  OFFER: 'Offer',
  REJECTED: 'Rejected',
};

export const applicationFormSchema = z.object({
  companyName: z.string().trim().min(1, 'Company name is required').max(180),
  roleTitle: z.string().trim().min(1, 'Role title is required').max(180),
  stage: z.enum(['WISHLIST', 'APPLIED', 'ONLINE_ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED']),
  domainId: z.string().optional(),
  resumeId: z.string().optional(),
  jobUrl: z
    .string()
    .trim()
    .optional()
    .refine(
      (val) => !val || val.startsWith('http://') || val.startsWith('https://'),
      'Job URL must start with http:// or https://'
    ),
  location: z.string().max(150).optional(),
  ctcOrStipend: z.string().max(120).optional(),
  appliedDate: z.string().optional(),
  nextActionDate: z.string().optional(),
  notes: z.string().max(5000).optional(),
});

export type ApplicationFormValues = z.infer<typeof applicationFormSchema>;
