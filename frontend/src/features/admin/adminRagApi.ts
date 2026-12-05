import { apiRequest } from '@/lib/apiClient';
import type { KnowledgeDocumentDto } from '@/types/api';

export const adminRagApi = {
  listDocuments: () => apiRequest<KnowledgeDocumentDto[]>('/admin/rag/documents'),

  uploadDocument: (params: {
    file: File;
    title?: string;
    domainId?: string;
    topicId?: string;
  }) => {
    const formData = new FormData();
    formData.append('file', params.file);
    const query = new URLSearchParams();
    if (params.title) query.set('title', params.title);
    if (params.domainId) query.set('domainId', params.domainId);
    if (params.topicId) query.set('topicId', params.topicId);
    const qs = query.toString();
    return apiRequest<KnowledgeDocumentDto>(`/admin/rag/documents/upload${qs ? `?${qs}` : ''}`, {
      method: 'POST',
      body: formData,
    });
  },

  ingestText: (body: {
    title: string;
    sourceType: 'MARKDOWN' | 'SYLLABUS';
    content: string;
    domainId?: string;
    topicId?: string;
  }) =>
    apiRequest<KnowledgeDocumentDto>('/admin/rag/documents', {
      method: 'POST',
      body,
    }),

  deleteDocument: (documentId: string) =>
    apiRequest<void>(`/admin/rag/documents/${documentId}`, {
      method: 'DELETE',
    }),
};
