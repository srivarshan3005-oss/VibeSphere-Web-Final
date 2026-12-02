import { useCallback, useEffect, useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import { EmptyState, ErrorState, LoadingState } from '../States';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { earthApi, type Level, type UpdateDto } from '../../lib/earth/earthApi';
import { canManage } from '../../lib/earth/rules';

export default function MissionUpdates({ missionId, level, userId }: { missionId: number; level: Level; userId: number }) {
  const [items, setItems] = useState<UpdateDto[] | null>(null);
  const [error, setError] = useState('');
  const [body, setBody] = useState('');
  const [notice, setNotice] = useState('');
  const manage = canManage(level);

  const load = useCallback(async () => {
    setError('');
    try {
      setItems(await earthApi.updates(missionId));
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load updates.'));
    }
  }, [missionId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function post(e: FormEvent) {
    e.preventDefault();
    if (!body.trim()) return;
    setNotice('');
    try {
      await earthApi.postUpdate(missionId, body.trim());
      setBody('');
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not post.'));
    }
  }

  async function act(fn: () => Promise<unknown>, fallback: string, done = '') {
    try {
      await fn();
      setNotice(done);
      await load();
    } catch (err) {
      setError(getErrorMessage(err, fallback));
    }
  }

  return (
    <div>
      {error ? <ErrorState message={error} onRetry={load} /> : null}
      {notice ? <Banner tone="info" text={notice} onDismiss={() => setNotice('')} /> : null}
      <form onSubmit={post} className="world-form" aria-label="Post an update" noValidate>
        <TextField label="Share an update or start a discussion" multiline rows={3} value={body} onChange={e => setBody(e.target.value)} maxLength={4000} />
        <Button type="submit">Post</Button>
      </form>
      {!error && items === null ? <LoadingState message="Loading updates…" /> : null}
      {items && items.length === 0 ? <EmptyState icon="comment" title="No updates yet" message="Be the first to post." /> : null}
      <ul className="life-list" aria-label="Updates">
        {items?.map(u => (
          <li key={u.id}>
            <strong>@{u.authorUsername}</strong> · {new Date(u.createdAt).toLocaleDateString()}{u.hidden ? ' · hidden from others' : ''}
            <p>{u.body}</p>
            <div className="earth-actions">
              {manage ? <Button variant="ghost" onClick={() => void act(() => (u.hidden ? earthApi.unhideUpdate(missionId, u.id) : earthApi.hideUpdate(missionId, u.id)), 'Could not change visibility.')}>{u.hidden ? 'Unhide' : 'Hide'}</Button> : null}
              {u.authorId !== userId ? <Button variant="ghost" onClick={() => void act(() => earthApi.reportUpdate(missionId, u.id, 'Inappropriate or misleading'), 'Could not report.', 'Reported to the moderators.')}>Report</Button> : null}
            </div>
          </li>
        ))}
      </ul>
    </div>
  );
}
