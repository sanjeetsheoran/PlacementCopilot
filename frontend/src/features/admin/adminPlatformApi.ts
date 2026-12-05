import { apiRequest } from '@/lib/apiClient';
import type {
  AdminStudentDetailDto,
  AdminStudentSummaryDto,
  AiConfigDto,
  PageResponse,
  PlatformAnalyticsDto,
} from '@/types/api';

export const adminPlatformApi = {
  listStudents: (params?: {
    search?: string;
    active?: '' | 'true' | 'false';
    page?: number;
    size?: number;
  }) => {
    const query = new URLSearchParams();
    if (params?.search?.trim()) query.set('search', params.search.trim());
    if (params?.active === 'true' || params?.active === 'false') {
      query.set('active', params.active);
    }
    query.set('page', String(params?.page ?? 0));
    query.set('size', String(params?.size ?? 20));
    return apiRequest<PageResponse<AdminStudentSummaryDto>>(`/admin/students?${query.toString()}`);
  },

  getStudentDetail: (userId: string) =>
    apiRequest<AdminStudentDetailDto>(`/admin/students/${userId}`),

  updateStudentStatus: (userId: string, body: { active: boolean; reason: string }) =>
    apiRequest<AdminStudentSummaryDto>(`/admin/students/${userId}/status`, {
      method: 'PATCH',
      body,
    }),

  listAiConfigs: () => apiRequest<AiConfigDto[]>('/admin/ai-configs'),

  updateAiConfig: (
    featureKey: string,
    body: {
      modelName: string;
      fallbackModelName?: string | null;
      temperature: number;
      maxOutputTokens: number;
      dailyUserLimit: number;
      systemPromptOverride?: string | null;
      enabled: boolean;
    }
  ) =>
    apiRequest<AiConfigDto>(`/admin/ai-configs/${featureKey}`, {
      method: 'PUT',
      body,
    }),

  getPlatformAnalytics: () => apiRequest<PlatformAnalyticsDto>('/admin/analytics/platform'),
};
