import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import { ConfirmDialog } from '../components/Dialog';
import { ErrorState, LoadingState } from '../components/States';
import QuickAdd from '../components/life/QuickAdd';
import { useAuth } from '../auth/authContext';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import {
  lifeApi, type BranchComparison, type BranchKind, type GoalCategory, type JourneyDetail, type TimelineEvent,
} from '../lib/life/lifeApi';
import { CATEGORY_LABEL, groupGoals, groupTimelineByMonth, hasErrors, validateGoal, validateReflection, type Errors } from '../lib/life/rules';
import PageHeader from './PageHeader';

const BRANCH_KINDS: { value: BranchKind; label: string }[] = [
  { value: 'ACTUAL', label: 'Actual path' },
  { value: 'ALTERNATIVE', label: 'Alternative' },
  { value: 'FUTURE', label: 'Future possibility' },
];

export default function LifeJourneyPage() {
  const { journeyId } = useParams();
  const id = Number(journeyId);
  const navigate = useNavigate();
  const { user } = useAuth();
  const [detail, setDetail] = useState<JourneyDetail | null>(null);
  const [error, setError] = useState('');
  const [actionError, setActionError] = useState('');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [timeline, setTimeline] = useState<TimelineEvent[] | null>(null);
  const [comparison, setComparison] = useState<BranchComparison | null>(null);
  const [cmpA, setCmpA] = useState('');
  const [cmpB, setCmpB] = useState('');
  useDocumentTitle(detail?.journey.title ?? 'Journey');

  const load = useCallback(async () => {
    if (!Number.isFinite(id)) {
      setError('This journey does not exist.');
      return;
    }
    setError('');
    try {
      setDetail(await lifeApi.get(id));
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load this journey.'));
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  /** Runs a mutation, then reloads. Failures show in a banner; nothing is silently swallowed. */
  async function act(fn: () => Promise<unknown>, failure: string) {
    setActionError('');
    try {
      await fn();
      setTimeline(null);
      setComparison(null);
      await load();
    } catch (e) {
      setActionError(getErrorMessage(e, failure));
    }
  }

  if (error) return <section className="page"><PageHeader title="Journey" back /><ErrorState message={error} onRetry={load} /></section>;
  if (!detail) return <section className="page"><PageHeader title="Journey" back /><LoadingState message="Loading journey…" /></section>;

  const canEdit = detail.journey.myAccess === 'EDIT' || detail.journey.myAccess === 'OWNER';
  const isOwner = detail.journey.myAccess === 'OWNER';

  async function showTimeline() {
    await act(async () => undefined, '');
    try {
      setTimeline(await lifeApi.timeline(id));
    } catch (e) {
      setActionError(getErrorMessage(e, 'Could not load the timeline.'));
    }
  }

  async function runCompare() {
    setActionError('');
    if (!cmpA || !cmpB || cmpA === cmpB) {
      setActionError('Choose two different branches to compare.');
      return;
    }
    try {
      setComparison(await lifeApi.compare(id, Number(cmpA), Number(cmpB)));
    } catch (e) {
      setActionError(getErrorMessage(e, 'Could not compare the branches.'));
    }
  }

  return (
    <section className="page life-journey">
      <PageHeader
        title={detail.journey.title}
        subtitle={`${detail.journey.visibility.toLowerCase()} · ${detail.journey.myAccess.toLowerCase()} access`}
        back
        action={isOwner ? <Button variant="ghost" icon="trash" onClick={() => setConfirmDelete(true)}>Delete</Button> : undefined}
      />
      {detail.journey.description ? <p>{detail.journey.description}</p> : null}
      {actionError ? <Banner text={actionError} onDismiss={() => setActionError('')} /> : null}

      <div className="life-progress" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={detail.overallProgress} aria-label="Overall goal progress">
        <div className="life-progress-bar" style={{ width: `${detail.overallProgress}%` }} />
        <span>{detail.overallProgress}% overall</span>
      </div>

      <section aria-labelledby="goals-h" className="life-section">
        <h2 id="goals-h">Goals</h2>
        {detail.goals.length === 0 ? <p className="field-hint">No goals yet.</p> : null}
        {groupGoals(detail.goals).map(group => (
          <div key={group.category}>
            <h3>{CATEGORY_LABEL[group.category]}</h3>
            <ul className="life-list">
              {group.goals.map(g => (
                <li key={g.id}>
                  <span>{g.title} <em>({g.status.toLowerCase()}{g.targetDate ? `, by ${g.targetDate}` : ''})</em></span>
                  {canEdit ? (
                    <span className="life-row-actions">
                      <label className="visually-hidden" htmlFor={`gp-${g.id}`}>Progress for {g.title}</label>
                      <input id={`gp-${g.id}`} type="range" min={0} max={100} step={5} defaultValue={g.progress}
                        onMouseUp={e => void act(() => lifeApi.updateGoal(g.id, { title: g.title, category: g.category, status: g.status, branchId: g.branchId, targetDate: g.targetDate, progress: Number((e.target as HTMLInputElement).value) }), 'Could not update progress.')}
                        onKeyUp={e => void act(() => lifeApi.updateGoal(g.id, { title: g.title, category: g.category, status: g.status, branchId: g.branchId, targetDate: g.targetDate, progress: Number((e.target as HTMLInputElement).value) }), 'Could not update progress.')} />
                      <Button variant="ghost" onClick={() => void act(() => lifeApi.updateGoal(g.id, { title: g.title, category: g.category, branchId: g.branchId, targetDate: g.targetDate, status: 'ACHIEVED' }), 'Could not mark achieved.')} disabled={g.status === 'ACHIEVED'}>Achieved</Button>
                      <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeGoal(g.id), 'Could not delete the goal.')}>Delete</Button>
                    </span>
                  ) : <span>{g.progress}%</span>}
                </li>
              ))}
            </ul>
          </div>
        ))}
        {canEdit ? <GoalForm onAdd={(title, category, targetDate) => act(() => lifeApi.addGoal(id, { title, category, targetDate: targetDate || null }), 'Could not add the goal.')} /> : null}
      </section>

      <section aria-labelledby="branches-h" className="life-section">
        <h2 id="branches-h">Paths and branches</h2>
        {detail.branches.length === 0 ? <p className="field-hint">No branches yet. Add your actual path and alternatives to compare.</p> : null}
        <ul className="life-list">
          {detail.branches.map(b => (
            <li key={b.id}>
              <span>{b.title} <em>({b.kind.toLowerCase()})</em></span>
              {canEdit ? <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeBranch(b.id), 'Could not delete the branch.')}>Delete</Button> : null}
            </li>
          ))}
        </ul>
        {canEdit ? <QuickAdd label="New branch title" options={BRANCH_KINDS} optionLabel="Branch type" onAdd={(t, k) => act(() => lifeApi.addBranch(id, { title: t, kind: k as BranchKind }), 'Could not add the branch.')} /> : null}
        {detail.branches.length >= 2 ? (
          <div className="life-compare">
            <label htmlFor="cmp-a" className="field-label">Compare</label>
            <select id="cmp-a" className="input" value={cmpA} onChange={e => setCmpA(e.target.value)}>
              <option value="">First branch</option>
              {detail.branches.map(b => <option key={b.id} value={b.id}>{b.title}</option>)}
            </select>
            <label htmlFor="cmp-b" className="visually-hidden">Second branch</label>
            <select id="cmp-b" className="input" value={cmpB} onChange={e => setCmpB(e.target.value)}>
              <option value="">Second branch</option>
              {detail.branches.map(b => <option key={b.id} value={b.id}>{b.title}</option>)}
            </select>
            <Button variant="secondary" onClick={() => void runCompare()}>Compare branches</Button>
          </div>
        ) : null}
        {comparison ? (
          <table className="life-table" aria-label="Branch comparison">
            <thead><tr><th scope="col">Measure</th><th scope="col">{comparison.a.title}</th><th scope="col">{comparison.b.title}</th></tr></thead>
            <tbody>
              {([['Goals', 'goals'], ['Goals achieved', 'goalsAchieved'], ['Average progress %', 'averageProgress'], ['Milestones', 'milestones'], ['Milestones done', 'milestonesCompleted'], ['Decisions', 'decisions']] as const).map(([label, key]) => (
                <tr key={key}><th scope="row">{label}</th><td>{comparison.a[key]}</td><td>{comparison.b[key]}</td></tr>
              ))}
            </tbody>
          </table>
        ) : null}
      </section>

      <section aria-labelledby="ms-h" className="life-section">
        <h2 id="ms-h">Milestones</h2>
        <ul className="life-list">
          {detail.milestones.map(m => (
            <li key={m.id}>
              <label>
                <input type="checkbox" checked={m.completed} disabled={!canEdit}
                  onChange={() => void act(() => lifeApi.updateMilestone(m.id, { title: m.title, dueDate: m.dueDate, goalId: m.goalId, branchId: m.branchId, completed: !m.completed }), 'Could not update the milestone.')} />
                {' '}{m.title}{m.dueDate ? ` (due ${m.dueDate})` : ''}
              </label>
              {canEdit ? <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeMilestone(m.id), 'Could not delete the milestone.')}>Delete</Button> : null}
            </li>
          ))}
        </ul>
        {detail.milestones.length === 0 ? <p className="field-hint">No milestones yet.</p> : null}
        {canEdit ? <QuickAdd label="New milestone" onAdd={t => act(() => lifeApi.addMilestone(id, { title: t }), 'Could not add the milestone.')} /> : null}
      </section>

      <section aria-labelledby="dec-h" className="life-section">
        <h2 id="dec-h">Decisions</h2>
        <ul className="life-list">
          {detail.decisions.map(d => (
            <li key={d.id}>
              <span>{d.title}{d.chosenOption ? ` → ${d.chosenOption}` : ''}</span>
              {canEdit ? <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeDecision(d.id), 'Could not delete the decision.')}>Delete</Button> : null}
            </li>
          ))}
        </ul>
        {detail.decisions.length === 0 ? <p className="field-hint">No decisions recorded.</p> : null}
        {canEdit ? <QuickAdd label="Decision to record" onAdd={t => act(() => lifeApi.addDecision(id, { title: t }), 'Could not add the decision.')} /> : null}
      </section>

      <section aria-labelledby="hab-h" className="life-section">
        <h2 id="hab-h">Habits</h2>
        <ul className="life-list">
          {detail.habits.map(h => (
            <li key={h.id}>
              <span>{h.title} · streak {h.currentStreak} · {h.checkinsLast30Days}/30 days</span>
              {canEdit ? (
                <span className="life-row-actions">
                  <Button variant="secondary" icon="check" onClick={() => void act(() => lifeApi.checkin(h.id), 'Could not check in.')}>Check in today</Button>
                  <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeHabit(h.id), 'Could not delete the habit.')}>Delete</Button>
                </span>
              ) : null}
            </li>
          ))}
        </ul>
        {detail.habits.length === 0 ? <p className="field-hint">No habits yet.</p> : null}
        {canEdit ? <QuickAdd label="New daily habit" onAdd={t => act(() => lifeApi.addHabit(id, t), 'Could not add the habit.')} /> : null}
      </section>

      <section aria-labelledby="ref-h" className="life-section">
        <h2 id="ref-h">Reflections and journal</h2>
        <ul className="life-list">
          {detail.reflections.map(r => (
            <li key={r.id}>
              <span>
                <strong>{r.kind === 'JOURNAL' ? (r.sharedWithMembers ? 'Journal (shared)' : 'Private journal') : 'Reflection'}</strong> · {r.createdAt.slice(0, 10)}
                <br />{r.body}
                {r.attachmentUrl ? <><br /><a href={r.attachmentUrl} rel="noopener noreferrer" target="_blank">Attachment</a></> : null}
              </span>
              {user && r.authorId === user.id ? (
                <Button variant="ghost" icon="trash" onClick={() => void act(() => lifeApi.removeReflection(r.id), 'Could not delete the entry. Only its author can.')}>Delete</Button>
              ) : null}
            </li>
          ))}
        </ul>
        {detail.reflections.length === 0 ? <p className="field-hint">Nothing written yet.</p> : null}
        {canEdit ? <ReflectionForm onAdd={(body, kind, attachmentUrl, shared) => act(() => lifeApi.addReflection(id, { body, kind, attachmentUrl: attachmentUrl || undefined, sharedWithMembers: shared }), 'Could not save the entry.')} /> : null}
      </section>

      <section aria-labelledby="tl-h" className="life-section">
        <h2 id="tl-h">Timeline</h2>
        <Button variant="secondary" onClick={() => void showTimeline()}>{timeline ? 'Refresh timeline' : 'Show timeline'}</Button>
        {timeline && timeline.length === 0 ? <p className="field-hint">Nothing dated yet. Add target dates, milestones or decisions.</p> : null}
        {timeline ? groupTimelineByMonth(timeline).map(g => (
          <div key={g.month}>
            <h3>{g.month}</h3>
            <ul className="life-list">{g.events.map(e => <li key={`${e.type}-${e.id}`}><span>{e.date} · {e.type.replace('_', ' ').toLowerCase()} · {e.title}</span></li>)}</ul>
          </div>
        )) : null}
      </section>

      <section aria-labelledby="mem-h" className="life-section">
        <h2 id="mem-h">Sharing</h2>
        <ul className="life-list">
          {detail.members.map(m => (
            <li key={m.userId}>
              <span>User #{m.userId} · {m.role.toLowerCase()}</span>
              {isOwner ? <Button variant="ghost" onClick={() => void act(() => lifeApi.removeMember(id, m.userId), 'Could not remove the member.')}>Remove</Button> : null}
            </li>
          ))}
        </ul>
        {detail.members.length === 0 ? <p className="field-hint">Not shared with anyone.</p> : null}
        {isOwner ? <MemberForm onAdd={(u, role) => act(() => lifeApi.setMember(id, u, role), 'Could not share with that user. Check the username.')} /> : null}
      </section>

      <ConfirmDialog open={confirmDelete} title="Delete this journey?" message="It disappears for everyone it is shared with." confirmLabel="Delete journey" destructive
        onCancel={() => setConfirmDelete(false)}
        onConfirm={() => { void lifeApi.remove(id).then(() => navigate('/life')).catch(e => { setConfirmDelete(false); setActionError(getErrorMessage(e, 'Could not delete the journey.')); }); }} />
    </section>
  );
}

function GoalForm({ onAdd }: { onAdd: (title: string, category: GoalCategory, targetDate: string) => Promise<void> }) {
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState<GoalCategory>('OTHER');
  const [targetDate, setTargetDate] = useState('');
  const [errors, setErrors] = useState<Errors<'title' | 'targetDate'>>({});
  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateGoal({ title, targetDate });
    setErrors(found);
    if (hasErrors(found)) return;
    await onAdd(title.trim(), category, targetDate);
    setTitle('');
    setTargetDate('');
  }
  return (
    <form className="life-quickadd" onSubmit={submit} noValidate aria-label="Add goal">
      <label className="visually-hidden" htmlFor="goal-title">Goal title</label>
      <input id="goal-title" className="input" placeholder="New goal" maxLength={160} value={title} onChange={e => setTitle(e.target.value)} aria-invalid={errors.title ? true : undefined} />
      <label className="visually-hidden" htmlFor="goal-cat">Category</label>
      <select id="goal-cat" className="input" value={category} onChange={e => setCategory(e.target.value as GoalCategory)}>
        {(Object.keys(CATEGORY_LABEL) as GoalCategory[]).map(c => <option key={c} value={c}>{CATEGORY_LABEL[c]}</option>)}
      </select>
      <label className="visually-hidden" htmlFor="goal-date">Target date</label>
      <input id="goal-date" className="input" type="date" value={targetDate} onChange={e => setTargetDate(e.target.value)} />
      <Button type="submit" icon="plus">Add goal</Button>
      {errors.title ? <p className="field-error" role="alert">{errors.title}</p> : null}
      {errors.targetDate ? <p className="field-error" role="alert">{errors.targetDate}</p> : null}
    </form>
  );
}

function ReflectionForm({ onAdd }: { onAdd: (body: string, kind: 'REFLECTION' | 'JOURNAL', attachmentUrl: string, shared: boolean) => Promise<void> }) {
  const [body, setBody] = useState('');
  const [kind, setKind] = useState<'REFLECTION' | 'JOURNAL'>('JOURNAL');
  const [attachmentUrl, setAttachmentUrl] = useState('');
  const [shared, setShared] = useState(false);
  const [errors, setErrors] = useState<Errors<'body' | 'attachmentUrl'>>({});
  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateReflection({ body, attachmentUrl });
    setErrors(found);
    if (hasErrors(found)) return;
    await onAdd(body.trim(), kind, attachmentUrl.trim(), shared);
    setBody('');
    setAttachmentUrl('');
  }
  return (
    <form className="life-reflection-form" onSubmit={submit} noValidate aria-label="Add reflection">
      <label htmlFor="ref-kind" className="field-label">Entry type</label>
      <select id="ref-kind" className="input" value={kind} onChange={e => setKind(e.target.value as 'REFLECTION' | 'JOURNAL')}>
        <option value="JOURNAL">Journal (private to you unless shared)</option>
        <option value="REFLECTION">Reflection (visible to members)</option>
      </select>
      <label htmlFor="ref-body" className="field-label">Entry</label>
      <textarea id="ref-body" className="input" rows={4} maxLength={8000} value={body} onChange={e => setBody(e.target.value)} aria-invalid={errors.body ? true : undefined} />
      {errors.body ? <p className="field-error" role="alert">{errors.body}</p> : null}
      <label htmlFor="ref-att" className="field-label">Attachment link (optional)</label>
      <input id="ref-att" className="input" value={attachmentUrl} onChange={e => setAttachmentUrl(e.target.value)} placeholder="https://… or /uploads/…" />
      {errors.attachmentUrl ? <p className="field-error" role="alert">{errors.attachmentUrl}</p> : null}
      {kind === 'JOURNAL' ? (
        <label><input type="checkbox" checked={shared} onChange={e => setShared(e.target.checked)} /> Share this journal entry with members</label>
      ) : null}
      <Button type="submit" icon="send">Save entry</Button>
    </form>
  );
}

function MemberForm({ onAdd }: { onAdd: (username: string, role: 'VIEWER' | 'EDITOR') => Promise<void> }) {
  const [username, setUsername] = useState('');
  const [role, setRole] = useState<'VIEWER' | 'EDITOR'>('VIEWER');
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
    <form className="life-quickadd" onSubmit={submit} noValidate aria-label="Share journey">
      <label className="visually-hidden" htmlFor="member-username">Username to share with</label>
      <input id="member-username" className="input" placeholder="Username" maxLength={30} value={username} onChange={e => setUsername(e.target.value)} aria-invalid={error ? true : undefined} />
      <label className="visually-hidden" htmlFor="member-role">Role</label>
      <select id="member-role" className="input" value={role} onChange={e => setRole(e.target.value as 'VIEWER' | 'EDITOR')}>
        <option value="VIEWER">Viewer</option>
        <option value="EDITOR">Editor</option>
      </select>
      <Button type="submit" icon="plus">Share</Button>
      {error ? <p className="field-error" role="alert">{error}</p> : null}
    </form>
  );
}
