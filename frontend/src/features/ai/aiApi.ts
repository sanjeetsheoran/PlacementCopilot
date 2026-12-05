import { apiRequest } from '@/lib/apiClient';
import type {
  AiDifficulty,
  AiEvaluationDto,
  AiMentorBriefingDto,
  AiQuotaStatusDto,
  AiSessionDetailDto,
  AiSessionSummaryDto,
  AiSessionType,
  GeneratedQuestionsDto,
  InterviewTurnHistoryItem,
  MockInterviewSessionDto,
  MockInterviewTurnDto,
  PageResponse,
  PracticeQuestionType,
  StudyAssistantReplyDto,
  TopicStudyBlueprintDto,
} from '@/types/api';

export const aiApi = {
  listSessions: (params?: { type?: AiSessionType; page?: number; size?: number }) => {
    const query = new URLSearchParams();
    if (params?.type) query.set('type', params.type);
    query.set('page', String(params?.page ?? 0));
    query.set('size', String(params?.size ?? 20));
    return apiRequest<PageResponse<AiSessionSummaryDto>>(`/ai/sessions?${query.toString()}`);
  },

  getSessionDetail: (sessionId: string) =>
    apiRequest<AiSessionDetailDto>(`/ai/sessions/${sessionId}`),

  listEvaluations: (params?: { page?: number; size?: number }) => {
    const query = new URLSearchParams();
    query.set('page', String(params?.page ?? 0));
    query.set('size', String(params?.size ?? 10));
    return apiRequest<PageResponse<AiEvaluationDto>>(`/ai/evaluations?${query.toString()}`);
  },

  getQuota: () => apiRequest<AiQuotaStatusDto[]>('/ai/quota'),

  createStudySession: (body: { domainId?: string; topicId?: string; title?: string }) =>
    apiRequest<AiSessionSummaryDto>('/ai/study-assistant/sessions', {
      method: 'POST',
      body,
    }),

  sendStudyMessage: (sessionId: string, body: { message: string; includeRagContext?: boolean }) =>
    apiRequest<StudyAssistantReplyDto>(`/ai/study-assistant/sessions/${sessionId}/messages`, {
      method: 'POST',
      body,
    }),

  startMockInterview: (body: {
    domainId: string;
    topicId?: string;
    difficulty: AiDifficulty;
    targetRole?: string;
    questionCount: number;
    previousTurns?: InterviewTurnHistoryItem[];
  }) =>
    apiRequest<MockInterviewSessionDto>('/ai/mock-interviews', {
      method: 'POST',
      body,
    }),

  submitInterviewAnswer: (
    sessionId: string,
    body: { questionText?: string; userAnswer: string; previousTurns?: InterviewTurnHistoryItem[] }
  ) =>
    apiRequest<MockInterviewTurnDto>(`/ai/mock-interviews/${sessionId}/answer`, {
      method: 'POST',
      body,
    }),

  evaluateAnswer: (body: {
    topicId?: string;
    questionText: string;
    userAnswer: string;
    difficulty?: AiDifficulty;
  }) =>
    apiRequest<AiEvaluationDto>('/ai/evaluate-answer', {
      method: 'POST',
      body,
    }),

  generateQuestions: (body: {
    domainId?: string;
    topicId: string;
    subtopicId?: string;
    questionType: PracticeQuestionType;
    difficulty: AiDifficulty;
    count: number;
  }) =>
    apiRequest<GeneratedQuestionsDto>('/ai/questions/generate', {
      method: 'POST',
      body,
    }),

  generateMentorBriefing: (body?: { focusArea?: string }) =>
    apiRequest<AiMentorBriefingDto>('/ai/mentor/briefing', {
      method: 'POST',
      body: body ?? {},
    }),

  getTopicBlueprint: async (topicId: string): Promise<TopicStudyBlueprintDto | null> => {
    const res = await apiRequest<TopicStudyBlueprintDto | undefined>(
      `/ai/roadmap/topics/${topicId}/study-blueprint`
    );
    return res ?? null;
  },

  generateTopicBlueprint: (topicId: string, domainId?: string) =>
    apiRequest<TopicStudyBlueprintDto>(`/ai/roadmap/topics/${topicId}/study-blueprint`, {
      method: 'POST',
      body: domainId ? { domainId } : {},
    }),

  saveTopicBlueprintNotes: (topicId: string, notes: string) =>
    apiRequest<TopicStudyBlueprintDto>(`/ai/roadmap/topics/${topicId}/study-blueprint/notes`, {
      method: 'PUT',
      body: { notes },
    }),
};
