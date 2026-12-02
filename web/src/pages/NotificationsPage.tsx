import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Button from '../components/Button';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { announceNotificationsChanged, notificationsApi, type NotificationItem } from '../lib/notifications';
import PageHeader from './PageHeader';

export default function NotificationsPage() {
  useDocumentTitle('Notifications');
  const [items, setItems] = useState<NotificationItem[] | null>(null);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      setItems(await notificationsApi.list());
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load notifications.'));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function open(n: NotificationItem) {
    if (n.read) return;
    try {
      await notificationsApi.markRead(n.id);
      announceNotificationsChanged();
      setItems(list => list?.map(x => (x.id === n.id ? { ...x, read: true } : x)) ?? null);
    } catch {
      /* navigating still works; the item simply stays unread */
    }
  }

  async function readAll() {
    try {
      await notificationsApi.markAllRead();
      announceNotificationsChanged();
      await load();
    } catch (e) {
      setError(getErrorMessage(e, 'Could not mark all as read.'));
    }
  }

  const unread = items?.filter(n => !n.read).length ?? 0;

  return (
    <section className="page">
      <PageHeader title="Notifications" subtitle="Things that happened to you or your work. You only see items for places you can still access." action={unread > 0 ? <Button variant="secondary" onClick={() => void readAll()}>Mark all as read</Button> : undefined} />
      {error ? <ErrorState message={error} onRetry={load} /> : null}
      {!error && items === null ? <LoadingState message="Loading notifications…" /> : null}
      {items && items.length === 0 ? <EmptyState icon="alert" title="Nothing new" message="When something happens that involves you, it will show up here." /> : null}
      {items && items.length > 0 ? (
        <ul className="life-list" aria-label="Notifications">
          {items.map(n => (
            <li key={n.id} className={n.read ? 'notif notif-read' : 'notif notif-unread'}>
              {n.link ? <Link to={n.link} onClick={() => void open(n)}>{n.text}</Link> : <button type="button" className="link-btn" onClick={() => void open(n)}>{n.text}</button>}
              {' '}<span className="field-hint">{new Date(n.createdAt).toLocaleString()}{n.read ? '' : ' · unread'}</span>
            </li>
          ))}
        </ul>
      ) : null}
    </section>
  );
}
