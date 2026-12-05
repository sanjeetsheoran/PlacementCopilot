import { apiRequest, getAccessToken } from '@/lib/apiClient';
import type {
  ResumeAnalysisDto,
  ResumeAnalysisHistoryItemDto,
  ResumeDetailDto,
  ResumeJdMatchDto,
  ResumeSummaryDto,
} from '@/types/api';

const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL?.replace(/\/+$/, '') || 'http://localhost:8080/api/v1';

export const resumeApi = {
  listResumes: () => apiRequest<ResumeSummaryDto[]>('/resumes'),

  listAnalysisHistory: () => apiRequest<ResumeAnalysisHistoryItemDto[]>('/resumes/analyses'),

  uploadResume: (file: File, isPrimary?: boolean) => {
    const formData = new FormData();
    formData.append('file', file);
    const query = isPrimary ? '?isPrimary=true' : '';
    return apiRequest<ResumeSummaryDto>(`/resumes${query}`, {
      method: 'POST',
      body: formData,
    });
  },

  getResumeDetail: (resumeId: string) =>
    apiRequest<ResumeDetailDto>(`/resumes/${resumeId}`),

  setPrimary: (resumeId: string) =>
    apiRequest<ResumeSummaryDto>(`/resumes/${resumeId}/primary`, {
      method: 'PATCH',
    }),

  deleteResume: (resumeId: string) =>
    apiRequest<void>(`/resumes/${resumeId}`, {
      method: 'DELETE',
    }),

  downloadResumeBlob: async (resumeId: string): Promise<Blob> => {
    const token = getAccessToken();
    const res = await fetch(`${API_BASE_URL}/resumes/${resumeId}/download`, {
      method: 'GET',
      credentials: 'include',
      headers: token ? { Authorization: `Bearer ${token}` } : undefined,
    });
    if (!res.ok) {
      throw new Error('Failed to download resume file');
    }
    return res.blob();
  },

  analyzeResume: (resumeId: string, body?: { targetRole?: string }) =>
    apiRequest<ResumeAnalysisDto>(`/resumes/${resumeId}/analyze`, {
      method: 'POST',
      body: body ?? {},
    }),

  matchJobDescription: (
    resumeId: string,
    body: { targetRole?: string; companyName?: string; jobDescriptionText: string }
  ) =>
    apiRequest<ResumeJdMatchDto>(`/resumes/${resumeId}/match-jd`, {
      method: 'POST',
      body,
    }),
};
