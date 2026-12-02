import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { me, mockApi, ok, renderApp } from './test/helpers';
import type { NotificationItem } from './lib/notifications';

beforeEach(() => {
  localStorage.clear();
});

const signedIn = { 'GET /users/me': () => ok(me), 'GET /stories': () => ok([]) };
const item = (over: Partial<NotificationItem> = {}): NotificationItem => ({ id: 1, type: 'ME_JOINED', text: '@sam joined your mission', link: '/earth/5', actorId: 2, actorUsername: 'sam', createdAt: '2026-01-01T00:00:00Z', read: false, ...over });

describe('Notifications', () => {
  it('shows an unread count with an accessible name', async () => {
    mockApi({ ...signedIn, 'GET /notifications/unread-count': () => ok({ count: 3 }), 'GET /earth/missions': () => ok([]) });
    renderApp('/earth');
    expect(await screen.findByRole('link', { name: 'Notifications, 3 unread' })).toHaveAttribute('href', '/notifications');
  });

  it('shows no badge and no error when the count cannot be loaded', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions': () => ok([]) });
    renderApp('/earth');
    expect(await screen.findByRole('link', { name: 'Notifications' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('shows the empty state', async () => {
    mockApi({ ...signedIn, 'GET /notifications': () => ok([]), 'GET /notifications/unread-count': () => ok({ count: 0 }) });
    renderApp('/notifications');
    expect(await screen.findByText('Nothing new')).toBeInTheDocument();
  });

  it('lists items with links and marks one read when opened', async () => {
    const calls = mockApi({
      ...signedIn,
      'GET /notifications': () => ok([item(), item({ id: 2, read: true, text: '@kim replied to your update', link: '/earth/6' })]),
      'GET /notifications/unread-count': () => ok({ count: 1 }),
      'POST /notifications/1/read': () => ({ status: 204 }),
      'GET /earth/5': () => ok({}),
    });
    renderApp('/notifications');
    const link = await screen.findByRole('link', { name: '@sam joined your mission' });
    expect(link).toHaveAttribute('href', '/earth/5');
    expect(screen.getByRole('link', { name: '@kim replied to your update' })).toBeInTheDocument();
    await userEvent.click(link);
    await waitFor(() => expect(calls.some(c => c.method === 'POST' && c.url === '/notifications/1/read')).toBe(true));
  });

  it('marks everything read', async () => {
    const calls = mockApi({
      ...signedIn,
      'GET /notifications': () => ok([item()]),
      'GET /notifications/unread-count': () => ok({ count: 1 }),
      'POST /notifications/read-all': () => ({ status: 204 }),
    });
    renderApp('/notifications');
    await userEvent.click(await screen.findByRole('button', { name: 'Mark all as read' }));
    await waitFor(() => expect(calls.some(c => c.method === 'POST' && c.url === '/notifications/read-all')).toBe(true));
  });
});
