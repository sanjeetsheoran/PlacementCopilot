import { apiRequest } from '@/lib/apiClient';
import type {
  DailyGoalDto,
  DailyGoalsResponse,
  HeatmapDayDto,
  PageResponse,
  StreakSummaryDto,
  StudySessionDto,
  WeeklySummaryDto,
} from '@/types/api';

export const productivityApi = {
  getGoals: (date?: string) => {
    const q = date ? `?date=${encodeURIComponent(date)}` : '';
    return apiRequest<DailyGoalsResponse>(`/productivity/goals${q}`);
  },

  createCustomGoal: (body: {
    goalDate?: string;
    title: string;
    domainId?: string;
    topicId?: string;
    targetMinutes?: number;
  }) =>
    apiRequest<DailyGoalDto>('/productivity/goals', {
      method: 'POST',
      body,
    }),

  updateGoal: (
    goalId: string,
    body: {
      title?: string;
      domainId?: string;
      topicId?: string;
      clearTopicLink?: boolean;
      targetMinutes?: number;
      completed?: boolean;
    }
  ) =>
    apiRequest<DailyGoalDto>(`/productivity/goals/${goalId}`, {
      method: 'PATCH',
      body,
    }),

  deleteGoal: (goalId: string) =>
    apiRequest<void>(`/productivity/goals/${goalId}`, {
      method: 'DELETE',
    }),

  startTimer: (body?: { domainId?: string; topicId?: string; subtopicId?: string; notes?: string }) =>
    apiRequest<StudySessionDto>('/productivity/sessions/timer/start', {
      method: 'POST',
      body: body ?? {},
    }),

  getActiveTimer: async (): Promise<StudySessionDto | null> => {
    const result = await apiRequest<StudySessionDto | undefined>('/productivity/sessions/timer/active');
    return result ?? null;
  },

  stopActiveTimer: (body?: { notes?: string }) =>
    apiRequest<StudySessionDto>('/productivity/sessions/timer/stop', {
      method: 'POST',
      body: body ?? {},
    }),

  logManualSession: (body: {
    sessionDate?: string;
    durationMinutes: number;
    domainId?: string;
    topicId?: string;
    notes?: string;
  }) =>
    apiRequest<StudySessionDto>('/productivity/sessions/manual', {
      method: 'POST',
      body,
    }),

  listSessions: (params?: { from?: string; to?: string; page?: number; size?: number }) => {
    const query = new URLSearchParams();
    if (params?.from) query.set('from', params.from);
    if (params?.to) query.set('to', params.to);
    query.set('page', String(params?.page ?? 0));
    query.set('size', String(params?.size ?? 10));
    return apiRequest<PageResponse<StudySessionDto>>(`/productivity/sessions?${query.toString()}`);
  },

  getStreak: () => apiRequest<StreakSummaryDto>('/productivity/streak'),

  getHeatmap: (days = 90) => apiRequest<HeatmapDayDto[]>(`/productivity/heatmap?days=${days}`),

  getWeeklySummary: () => apiRequest<WeeklySummaryDto>('/productivity/weekly-summary'),
};
