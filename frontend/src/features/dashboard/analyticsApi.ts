import { apiRequest } from '@/lib/apiClient';
import type { StudentActivityTrendDto, StudentDashboardOverviewDto } from '@/types/api';

export const analyticsApi = {
  getOverview: () => apiRequest<StudentDashboardOverviewDto>('/analytics/student/overview'),

  getTrend: (days = 30) => apiRequest<StudentActivityTrendDto>(`/analytics/student/trend?days=${days}`),
};
