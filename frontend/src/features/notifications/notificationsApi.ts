import { apiRequest } from '@/lib/apiClient';
import type { NotificationDto, NotificationFeedResponse, NotificationPreferencesDto } from '@/types/api';

export const notificationsApi = {
  list: (params?: { unreadOnly?: boolean; page?: number; size?: number }) => {
    const query = new URLSearchParams();
    if (params?.unreadOnly) query.set('unreadOnly', 'true');
    query.set('page', String(params?.page ?? 0));
    query.set('size', String(params?.size ?? 20));
    return apiRequest<NotificationFeedResponse>(`/notifications?${query.toString()}`);
  },

  getUnreadCount: () => apiRequest<{ unreadCount: number }>('/notifications/unread-count'),

  markRead: (notificationId: string) =>
    apiRequest<NotificationDto>(`/notifications/${notificationId}/read`, {
      method: 'PATCH',
    }),

  markAllRead: () =>
    apiRequest<void>('/notifications/read-all', {
      method: 'PATCH',
    }),

  getPreferences: () => apiRequest<NotificationPreferencesDto>('/notifications/preferences'),

  updatePreferences: (body: NotificationPreferencesDto) =>
    apiRequest<NotificationPreferencesDto>('/notifications/preferences', {
      method: 'PATCH',
      body,
    }),
};
