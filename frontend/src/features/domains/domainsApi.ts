import { apiRequest } from '@/lib/apiClient';
import type {
  DomainSummaryDto,
  DomainSyllabusDto,
  EnrolledDomainDto,
  OnboardingResponse,
} from '@/types/api';

export const domainsApi = {
  listActiveDomains: () => apiRequest<DomainSummaryDto[]>('/domains'),

  getMyDomains: () => apiRequest<EnrolledDomainDto[]>('/domains/me'),

  replaceMyDomains: (domains: Array<{ domainId: string; priorityWeight?: number }>) =>
    apiRequest<EnrolledDomainDto[]>('/domains/me', {
      method: 'PUT',
      body: { domains },
    }),

  enrollDomain: (domainId: string, priorityWeight?: number) =>
    apiRequest<EnrolledDomainDto>(`/domains/me/${domainId}`, {
      method: 'POST',
      body: priorityWeight !== undefined ? { priorityWeight } : undefined,
    }),

  removeDomain: (domainId: string) =>
    apiRequest<void>(`/domains/me/${domainId}`, {
      method: 'DELETE',
    }),

  getPublishedSyllabus: (domainId: string) =>
    apiRequest<DomainSyllabusDto>(`/domains/${domainId}/syllabus`),

  completeOnboarding: (payload: {
    selectedDomainIds: string[];
    targetRole?: string;
    dailyStudyMinutesTarget?: number;
  }) =>
    apiRequest<OnboardingResponse>('/users/me/onboarding', {
      method: 'PATCH',
      body: payload,
    }),
};
