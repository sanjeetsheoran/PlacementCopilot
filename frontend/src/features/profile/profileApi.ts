import { z } from 'zod';
import { apiRequest } from '@/lib/apiClient';
import type { ExperienceLevel, StudentProfileDto } from '@/types/api';

export interface UpdateProfilePayload {
  fullName?: string;
  collegeName?: string;
  degree?: string;
  graduationYear?: number | null;
  targetRole?: string;
  experienceLevel?: ExperienceLevel;
  dailyStudyMinutesTarget?: number;
  timezone?: string;
  githubUrl?: string;
  linkedinUrl?: string;
  bio?: string;
}

export const profileSchema = z.object({
  fullName: z.string().trim().min(2, 'Full name must be at least 2 characters').max(150),
  collegeName: z.string().trim().max(200).optional(),
  degree: z.string().trim().max(100).optional(),
  graduationYear: z
    .union([z.coerce.number().int().min(2000).max(2100), z.literal('')])
    .optional(),
  targetRole: z.string().trim().max(150).optional(),
  experienceLevel: z.enum(['FRESHER', 'INTERN', 'EXPERIENCED']),
  dailyStudyMinutesTarget: z.coerce
    .number()
    .int()
    .min(15, 'Minimum 15 minutes per day')
    .max(720, 'Maximum 720 minutes per day'),
  timezone: z.string().trim().min(1, 'Timezone is required').max(64),
  githubUrl: z
    .string()
    .trim()
    .max(255)
    .refine((v) => v === '' || /^https?:\/\/.+/.test(v), 'Must start with http:// or https://')
    .optional(),
  linkedinUrl: z
    .string()
    .trim()
    .max(255)
    .refine((v) => v === '' || /^https?:\/\/.+/.test(v), 'Must start with http:// or https://')
    .optional(),
  bio: z.string().trim().max(2000).optional(),
});

export type ProfileFormValues = z.infer<typeof profileSchema>;

export const profileApi = {
  getMyProfile(): Promise<StudentProfileDto> {
    return apiRequest<StudentProfileDto>('/users/me/profile');
  },

  updateMyProfile(payload: UpdateProfilePayload): Promise<StudentProfileDto> {
    return apiRequest<StudentProfileDto>('/users/me/profile', {
      method: 'PUT',
      body: payload,
    });
  },
};

export interface AdminStatusDto {
  status: string;
  adminUserId: string;
  timestamp: string;
}

export const adminApi = {
  getStatus(): Promise<AdminStatusDto> {
    return apiRequest<AdminStatusDto>('/admin/status');
  },
};
