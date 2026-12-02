import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import { ConfirmDialog } from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { hmApi, type EntryDto, type EntryKind, type GeneratedSummary, type SpaceDetail } from '../lib/humanity/hmApi';
import { hasErrors, isModerator, isVotableKind, KIND_LABEL, sortEntries, validateEntry, type Errors } from '../lib/humanity/rules';
import PageHeader from './PageHeader';

const KINDS = Object.keys(KIND_LABEL) as EntryKind[];

export default function HumanitySpacePage() {
  const id = Number(useParams().spaceId);
  const navigate = useNavigate();
  const [detail, setDetail] = useState<SpaceDetail | null>(null);
  const [entries, setEntries] = useState<EntryDto[] | null>(null);
  const [kind, setKind] = useState('');
  const [sort, setSort] = useState<'new' | 'top'>('new');
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [summary, setSummary] = useState<GeneratedSummary | null>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);
  useDocumentTitle(detail?.space.title ?? 'Space');

  const load = useCallback(async () => {
    if (!Number.isFinite(id)) {
      setError('This space does not exist.');
      return;
    }
    setError('');
    try {
      const [d, list] = await Promise.all([hmApi.space(id), hmApi.entries(id, kind)]);
      setDetail(d);
      setEntries(list);
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load this space.'));
    }
  }, [id, kind]);

  useEffect(() => {
    void load();
  }, [load]);

  async function act(fn: () => Promise<unknown>, failure: string) {
    setActionError('');
    try {
      await fn();
      setSummary(null);
      await load();
    } catch (e) {
      setActionError(getErrorMessage(e, failure));
    }
  }

  if (error) return <section className="page"><PageHeader title="Space" back /><ErrorState message={error} onRetry={load} /></section>;
  if (!detail || !entries) return <section className="page"><PageHeader title="Space" back /><LoadingState message="Loading space…" /></section>;

  const mod = isModerator(detail.space.myAccess);
  const owner = detail.space.myAccess === 'OWNER';

  return (
    <section className="page life-journey">
      <PageHeader title={detail.space.title} subtitle={`${detail.space.visibility.toLowerCase()} · you are ${detail.space.myAccess.toLowerCase()} · ${detail.openProposals} open proposals`} back
        action={owner ? <Button variant="ghost" icon="trash" onClick={() => setConfirmDelete(true)}>Delete</Button> : undefined} />
      {detail.space.description ? <p>{detail.space.description}</p> : null}
      {actionError ? <Banner text={actionError} onDismiss={() => setActionError('')} /> : null}

      <section className="life-section" aria-labelledby="new-entry-h">
        <h2 id="new-entry-h">Contribute</h2>
        <EntryForm onAdd={(k, title, body) => act(() => hmApi.createEntry(id, { kind: k, title, body }), 'Could not post your entry.')} />
      </section>

      <section className="life-section" aria-labelledby="entries-h">
        <h2 id="entries-h">Entries</h2>
        <div className="life-search">
          <label htmlFor="kind-filter" className="visually-hidden">Filter by type</label>
          <select id="kind-filter" className="input" value={kind} onChange={e => setKind(e.target.value)}>
            <option value="">All types</option>
            {KINDS.map(k => <option key={k} value={k}>{KIND_LABEL[k]}</option>)}
          </select>
          <label htmlFor="sort-by" className="visually-hidden">Sort</label>
          <select id="sort-by" className="input" value={sort} onChange={e => setSort(e.target.value as 'new' | 'top')}>
            <option value="new">Newest</option>
            <option value="top">Top scored</option>
          </select>
        </div>
        {entries.length === 0 ? <EmptyState icon="image" title="Nothing here yet" message="Be the first to share an idea or proposal." /> : null}
        <ul className="life-list">
          {sortEntries(entries, sort).map(e => (
            <li key={e.id}>
              <span>
                <Link to={`/humanity/entries/${e.id}`}><strong>{e.title}</strong></Link>
                {' '}<em>({KIND_LABEL[e.kind]}{e.kind === 'PROPOSAL' ? `, ${e.status.toLowerCase()}` : ''}{e.hidden ? ', hidden' : ''})</em>
                {e.sourceCount > 0 ? <> · {e.sourceCount} source{e.sourceCount === 1 ? '' : 's'}</> : null}
              </span>
              <span className="life-row-actions">
                {isVotableKind(e.kind) ? (
                  <>
                    <Button variant={e.votes.myVote === 1 ? 'primary' : 'secondary'} aria-pressed={e.votes.myVote === 1} aria-label={`Upvote ${e.title}`} onClick={() => void act(() => hmApi.vote(e.id, 1), 'Could not vote.')}>+1</Button>
                    <span aria-label={`Score ${e.votes.score}`}>{e.votes.score}</span>
                    <Button variant={e.votes.myVote === -1 ? 'primary' : 'secondary'} aria-pressed={e.votes.myVote === -1} aria-label={`Downvote ${e.title}`} onClick={() => void act(() => hmApi.vote(e.id, -1), 'Could not vote.')}>-1</Button>
                  </>
                ) : null}
                {mod ? <Button variant="ghost" onClick={() => void act(() => (e.hidden ? hmApi.unhide(e.id) : hmApi.hide(e.id)), 'Could not change visibility.')}>{e.hidden ? 'Unhide' : 'Hide'}</Button> : null}
              </span>
            </li>
          ))}
        </ul>
      </section>

      <section className="life-section" aria-labelledby="sum-h">
        <h2 id="sum-h">Summary</h2>
        <Button variant="secondary" onClick={() => void hmApi.summary(id).then(setSummary).catch(e => setActionError(getErrorMessage(e, 'Could not build the summary.')))}>Generate summary</Button>
        {summary ? (
          <div role="region" aria-label="Generated summary">
            <p><strong>Generated content</strong> ({summary.provider}). {summary.note}</p>
            <p>{summary.totalEntries} entries.</p>
            {summary.topEntries.length > 0 ? <><h3>Top scored</h3><ul className="life-list">{summary.topEntries.map(t => <li key={t}><span>{t}</span></li>)}</ul></> : null}
            {summary.openProposals.length > 0 ? <><h3>Open proposals</h3><ul className="life-list">{summary.openProposals.map(t => <li key={t}><span>{t}</span></li>)}</ul></> : null}
          </div>
        ) : null}
      </section>

      <section className="life-section" aria-labelledby="mem-h">
        <h2 id="mem-h">Members</h2>
        <ul className="life-list">
          {detail.members.map(m => <li key={m.userId}><span>User #{m.userId} · {m.role.toLowerCase()}</span></li>)}
        </ul>
        {detail.members.length === 0 ? <p className="field-hint">No extra members.</p> : null}
        {owner ? <MemberForm onAdd={(u, role) => act(() => hmApi.setMember(id, u, role), 'Could not add that member. Check the username.')} /> : null}
      </section>

      <ConfirmDialog open={confirmDelete} title="Delete this space?" message="Its entries disappear for everyone." confirmLabel="Delete space" destructive onCancel={() => setConfirmDelete(false)}
        onConfirm={() => { void hmApi.removeSpace(id).then(() => navigate('/humanity')).catch(e => { setConfirmDelete(false); setActionError(getErrorMessage(e, 'Could not delete the space.')); }); }} />
    </section>
  );
}

function EntryForm({ onAdd }: { onAdd: (kind: EntryKind, title: string, body: string) => Promise<void> }) {
  const [kind, setKind] = useState<EntryKind>('IDEA');
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [errors, setErrors] = useState<Errors<'title' | 'body'>>({});
  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateEntry({ title, body });
    setErrors(found);
    if (hasErrors(found)) return;
    await onAdd(kind, title.trim(), body.trim());
    setTitle('');
    setBody('');
  }
  return (
    <form className="life-reflection-form" onSubmit={submit} noValidate aria-label="New entry">
      <label htmlFor="entry-kind" className="field-label">Type</label>
      <select id="entry-kind" className="input" value={kind} onChange={e => setKind(e.target.value as EntryKind)}>
        {KINDS.map(k => <option key={k} value={k}>{KIND_LABEL[k]}</option>)}
      </select>
      <label htmlFor="entry-title" className="field-label">Title</label>
      <input id="entry-title" className="input" maxLength={200} value={title} onChange={e => setTitle(e.target.value)} aria-invalid={errors.title ? true : undefined} />
      {errors.title ? <p className="field-error" role="alert">{errors.title}</p> : null}
      <label htmlFor="entry-body" className="field-label">Details</label>
      <textarea id="entry-body" className="input" rows={4} maxLength={8000} value={body} onChange={e => setBody(e.target.value)} aria-invalid={errors.body ? true : undefined} />
      {errors.body ? <p className="field-error" role="alert">{errors.body}</p> : null}
      <Button type="submit" icon="send">Post</Button>
    </form>
  );
}

function MemberForm({ onAdd }: { onAdd: (username: string, role: 'MEMBER' | 'MODERATOR') => Promise<void> }) {
  const [username, setUsername] = useState('');
  const [role, setRole] = useState<'MEMBER' | 'MODERATOR'>('MEMBER');
  const [error, setError] = useState('');
  async function submit(e: FormEvent) {
    e.preventDefault();
    if (!/^[A-Za-z0-9_.-]{1,30}$/.test(username.trim())) {
      setError('Enter a valid username.');
      return;
    }
    setError('');
    await onAdd(username.trim(), role);
    setUsername('');
  }
  return (
    <form className="life-quickadd" onSubmit={submit} noValidate aria-label="Add member">
      <label className="visually-hidden" htmlFor="hm-member-username">Username to add</label>
      <input id="hm-member-username" className="input" placeholder="Username" maxLength={30} value={username} onChange={e => setUsername(e.target.value)} aria-invalid={error ? true : undefined} />
      <label className="visually-hidden" htmlFor="hm-member-role">Role</label>
      <select id="hm-member-role" className="input" value={role} onChange={e => setRole(e.target.value as 'MEMBER' | 'MODERATOR')}>
        <option value="MEMBER">Member</option>
        <option value="MODERATOR">Moderator</option>
      </select>
      <Button type="submit" icon="plus">Add</Button>
      {error ? <p className="field-error" role="alert">{error}</p> : null}
    </form>
  );
}
