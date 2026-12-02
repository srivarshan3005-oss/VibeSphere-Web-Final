import { api } from './api';

export type NotificationItem = { id: number; type: string; text: string; link: string | null; actorId: number | null; actorUsername: string | null; createdAt: string; read: boolean };

/** Notifications API (/api/notifications). The server only returns items for resources the user can still access. */
export const notificationsApi = {
  list: (page = 0) => api.get<NotificationItem[]>('/notifications', { params: { page } }).then(r => r.data),
  unreadCount: () => api.get<{ count: number }>('/notifications/unread-count').then(r => r.data.count),
  markRead: (id: number) => api.post(`/notifications/${id}/read`).then(r => r.data),
  markAllRead: () => api.post('/notifications/read-all').then(r => r.data),
};

export const NOTIFICATIONS_CHANGED = 'vibesphere:notifications-changed';
export const announceNotificationsChanged = () => window.dispatchEvent(new Event(NOTIFICATIONS_CHANGED));
