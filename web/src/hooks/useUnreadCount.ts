import { useEffect, useState } from 'react';
import { NOTIFICATIONS_CHANGED, notificationsApi } from '../lib/notifications';

/** Unread notification count for the signed-in user. Failures are silent: a missing badge is better than an error banner. */
export function useUnreadCount(enabled: boolean, pollMs = 60000): number {
  const [count, setCount] = useState(0);
  useEffect(() => {
    if (!enabled) return undefined;
    let alive = true;
    const refresh = () => {
      notificationsApi.unreadCount().then(c => { if (alive) setCount(c); }).catch(() => undefined);
    };
    refresh();
    const timer = window.setInterval(refresh, pollMs);
    window.addEventListener(NOTIFICATIONS_CHANGED, refresh);
    return () => {
      alive = false;
      window.clearInterval(timer);
      window.removeEventListener(NOTIFICATIONS_CHANGED, refresh);
    };
  }, [enabled, pollMs]);
  return count;
}
