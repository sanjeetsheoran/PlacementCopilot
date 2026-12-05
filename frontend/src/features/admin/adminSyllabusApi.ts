import { apiRequest } from '@/lib/apiClient';
import type {
  AdminDomainDto,
  AdminLearningResourceDto,
  AdminSubtopicDto,
  AdminTopicDto,
  AuditLogDto,
  DomainTopicMappingDto,
  PageResponse,
  PrerequisiteEdgeDto,
  SyllabusValidationReportDto,
  SyllabusVersionDto,
} from '@/types/api';

export const adminSyllabusApi = {
  // Domains
  listDomains: () => apiRequest<AdminDomainDto[]>('/admin/domains'),

  createDomain: (body: {
    slug: string;
    name: string;
    description: string;
    mandatory: boolean;
    defaultReadinessWeight: number;
    displayOrder: number;
    active?: boolean;
  }) =>
    apiRequest<AdminDomainDto>('/admin/domains', {
      method: 'POST',
      body,
    }),

  updateDomain: (
    domainId: string,
    body: {
      name: string;
      description: string;
      mandatory?: boolean;
      defaultReadinessWeight: number;
      displayOrder: number;
      active: boolean;
    }
  ) =>
    apiRequest<AdminDomainDto>(`/admin/domains/${domainId}`, {
      method: 'PUT',
      body,
    }),

  // Topics
  listTopics: () => apiRequest<AdminTopicDto[]>('/admin/topics'),

  createTopic: (body: {
    slug: string;
    title: string;
    description?: string;
    weight: number;
    estimatedHours: number;
    difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
    active?: boolean;
    domainAssignments?: Array<{
      domainId: string;
      syllabusVersionId: string;
      displayOrder: number;
      core: boolean;
    }>;
  }) =>
    apiRequest<AdminTopicDto>('/admin/topics', {
      method: 'POST',
      body,
    }),

  updateTopic: (
    topicId: string,
    body: {
      title: string;
      description?: string;
      weight: number;
      estimatedHours: number;
      difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
      active: boolean;
    }
  ) =>
    apiRequest<AdminTopicDto>(`/admin/topics/${topicId}`, {
      method: 'PUT',
      body,
    }),

  // Domain-Topic Mappings
  getDomainTopics: (domainId: string, syllabusVersionId?: string) => {
    const q = syllabusVersionId ? `?syllabusVersionId=${syllabusVersionId}` : '';
    return apiRequest<DomainTopicMappingDto[]>(`/admin/domains/${domainId}/topics${q}`);
  },

  replaceDomainTopics: (
    domainId: string,
    body: {
      syllabusVersionId: string;
      items: Array<{ topicId: string; displayOrder: number; core: boolean }>;
    }
  ) =>
    apiRequest<DomainTopicMappingDto[]>(`/admin/domains/${domainId}/topics`, {
      method: 'PUT',
      body,
    }),

  // Subtopics
  createSubtopic: (
    topicId: string,
    body: {
      title: string;
      description?: string;
      displayOrder: number;
      estimatedMinutes: number;
    }
  ) =>
    apiRequest<AdminSubtopicDto>(`/admin/topics/${topicId}/subtopics`, {
      method: 'POST',
      body,
    }),

  updateSubtopic: (
    subtopicId: string,
    body: {
      title: string;
      description?: string;
      displayOrder: number;
      estimatedMinutes: number;
      active: boolean;
    }
  ) =>
    apiRequest<AdminSubtopicDto>(`/admin/subtopics/${subtopicId}`, {
      method: 'PUT',
      body,
    }),

  deleteSubtopic: (subtopicId: string) =>
    apiRequest<void>(`/admin/subtopics/${subtopicId}`, {
      method: 'DELETE',
    }),

  // Prerequisites
  listPrerequisites: () => apiRequest<PrerequisiteEdgeDto[]>('/admin/prerequisites'),

  createPrerequisite: (body: { topicId: string; prerequisiteTopicId: string }) =>
    apiRequest<PrerequisiteEdgeDto>('/admin/prerequisites', {
      method: 'POST',
      body,
    }),

  deletePrerequisite: (edgeId: string) =>
    apiRequest<void>(`/admin/prerequisites/${edgeId}`, {
      method: 'DELETE',
    }),

  // Resources
  listResources: (topicId?: string) => {
    const q = topicId ? `?topicId=${topicId}` : '';
    return apiRequest<AdminLearningResourceDto[]>(`/admin/resources${q}`);
  },

  createResource: (body: {
    topicId: string;
    subtopicId?: string | null;
    title: string;
    resourceType: 'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES';
    url: string;
    difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
    displayOrder: number;
  }) =>
    apiRequest<AdminLearningResourceDto>('/admin/resources', {
      method: 'POST',
      body,
    }),

  deleteResource: (resourceId: string) =>
    apiRequest<void>(`/admin/resources/${resourceId}`, {
      method: 'DELETE',
    }),

  updateResource: (
    resourceId: string,
    body: {
      title: string;
      resourceType: 'ARTICLE' | 'VIDEO' | 'DOCUMENTATION' | 'PRACTICE' | 'NOTES';
      url: string;
      difficulty: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED';
      displayOrder: number;
      active: boolean;
    }
  ) =>
    apiRequest<AdminLearningResourceDto>(`/admin/resources/${resourceId}`, {
      method: 'PUT',
      body,
    }),

  // Syllabus Versions & Validation
  listSyllabusVersions: () => apiRequest<SyllabusVersionDto[]>('/admin/syllabus-versions'),

  createSyllabusVersion: (body: {
    versionCode: string;
    title: string;
    description?: string;
    cloneFromVersionId?: string;
  }) =>
    apiRequest<SyllabusVersionDto>('/admin/syllabus-versions', {
      method: 'POST',
      body,
    }),

  validateSyllabusVersion: (versionId: string) =>
    apiRequest<SyllabusValidationReportDto>(`/admin/syllabus-versions/${versionId}/validate`),

  publishSyllabusVersion: (versionId: string) =>
    apiRequest<SyllabusVersionDto>(`/admin/syllabus-versions/${versionId}/publish`, {
      method: 'POST',
    }),

  deactivateSyllabusVersion: (versionId: string) =>
    apiRequest<SyllabusVersionDto>(`/admin/syllabus-versions/${versionId}/deactivate`, {
      method: 'POST',
    }),

  // Audit Logs
  listAuditLogs: (
    page = 0,
    size = 20,
    filters?: { action?: string; entityType?: string }
  ) => {
    const query = new URLSearchParams();
    query.set('page', String(page));
    query.set('size', String(size));
    if (filters?.action?.trim()) query.set('action', filters.action.trim());
    if (filters?.entityType?.trim()) query.set('entityType', filters.entityType.trim());
    return apiRequest<PageResponse<AuditLogDto>>(`/admin/audit-logs?${query.toString()}`);
  },
};
