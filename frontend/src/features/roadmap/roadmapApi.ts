import { apiRequest } from '@/lib/apiClient';
import type {
  CompletedVaultTopicDto,
  PageResponse,
  ReadinessSummaryDto,
  RecommendedTopicDto,
  RoadmapTopicDetailDto,
  SubtopicToggleResponse,
  TopicNotesResponse,
  TopicToggleResponse,
  TrackStudyQueueDto,
} from '@/types/api';

export type RoadmapFilterStatus = 'ALL' | 'UNLOCKED' | 'IN_PROGRESS' | 'LOCKED' | 'COMPLETED';

export const roadmapApi = {
  getTrackQueue: (domainId: string, status: RoadmapFilterStatus = 'ALL') =>
    apiRequest<TrackStudyQueueDto>(`/roadmap/tracks/${domainId}/queue?status=${status}`),

  getTopicDetail: (topicId: string) =>
    apiRequest<RoadmapTopicDetailDto>(`/roadmap/topics/${topicId}`),

  getCompletedVault: (params: {
    domainId?: string;
    search?: string;
    page?: number;
    size?: number;
  }) => {
    const query = new URLSearchParams();
    if (params.domainId) query.set('domainId', params.domainId);
    if (params.search?.trim()) query.set('search', params.search.trim());
    query.set('page', String(params.page ?? 0));
    query.set('size', String(params.size ?? 20));
    return apiRequest<PageResponse<CompletedVaultTopicDto>>(`/roadmap/vault?${query.toString()}`);
  },

  getNextRecommended: () => apiRequest<RecommendedTopicDto[]>('/roadmap/next-recommended'),

  toggleSubtopic: (subtopicId: string, completed: boolean) =>
    apiRequest<SubtopicToggleResponse>(`/progress/subtopics/${subtopicId}`, {
      method: 'PATCH',
      body: { completed },
    }),

  toggleTopic: (topicId: string, completed: boolean, notes?: string) =>
    apiRequest<TopicToggleResponse>(`/progress/topics/${topicId}`, {
      method: 'PATCH',
      body: notes !== undefined ? { completed, notes } : { completed },
    }),

  updateTopicNotes: (topicId: string, notes: string) =>
    apiRequest<TopicNotesResponse>(`/progress/topics/${topicId}/notes`, {
      method: 'PATCH',
      body: { notes },
    }),

  getReadiness: () => apiRequest<ReadinessSummaryDto>('/progress/readiness'),
};
