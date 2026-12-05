import { apiRequest } from '@/lib/apiClient';
import type {
  ApplicationDetailDto,
  ApplicationStage,
  ApplicationSummaryDto,
} from '@/types/api';

export const applicationsApi = {
  list: (params?: { stage?: ApplicationStage | ''; search?: string }) => {
    const query = new URLSearchParams();
    if (params?.stage) query.set('stage', params.stage);
    if (params?.search) query.set('search', params.search);
    const qs = query.toString();
    return apiRequest<ApplicationSummaryDto[]>(`/applications${qs ? `?${qs}` : ''}`);
  },

  create: (body: {
    companyName: string;
    roleTitle: string;
    stage: ApplicationStage;
    domainId?: string;
    resumeId?: string;
    jobUrl?: string;
    location?: string;
    ctcOrStipend?: string;
    appliedDate?: string;
    nextActionDate?: string;
    notes?: string;
  }) =>
    apiRequest<ApplicationSummaryDto>('/applications', {
      method: 'POST',
      body,
    }),

  getDetail: (applicationId: string) =>
    apiRequest<ApplicationDetailDto>(`/applications/${applicationId}`),

  update: (
    applicationId: string,
    body: {
      companyName?: string;
      roleTitle?: string;
      domainId?: string;
      resumeId?: string;
      clearDomain?: boolean;
      clearResume?: boolean;
      jobUrl?: string;
      location?: string;
      ctcOrStipend?: string;
      appliedDate?: string;
      nextActionDate?: string;
      notes?: string;
    }
  ) =>
    apiRequest<ApplicationSummaryDto>(`/applications/${applicationId}`, {
      method: 'PATCH',
      body,
    }),

  moveStage: (
    applicationId: string,
    body: { stage: ApplicationStage; displayOrder?: number; note?: string }
  ) =>
    apiRequest<ApplicationSummaryDto>(`/applications/${applicationId}/stage`, {
      method: 'PATCH',
      body,
    }),

  remove: (applicationId: string) =>
    apiRequest<void>(`/applications/${applicationId}`, {
      method: 'DELETE',
    }),
};
