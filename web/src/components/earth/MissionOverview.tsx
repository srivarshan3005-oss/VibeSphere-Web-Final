import { useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { earthApi, type MissionDetail } from '../../lib/earth/earthApi';
import { canManage, IMPACT_LABEL, NEXT_STATUS, STATUS_LABEL } from '../../lib/earth/rules';

type Props = { detail: MissionDetail; onChanged: () => void };

export default function MissionOverview({ detail, onChanged }: Props) {
  const { mission, members, milestones, progress, impactTotals } = detail;
  const level = mission.myLevel;
  const manage = canManage(level);
  const [error, setError] = useState('');
  const [title, setTitle] = useState('');
  const [due, setDue] = useState('');
  const [username, setUsername] = useState('');
  const [role, setRole] = useState<'MEMBER' | 'COORDINATOR' | 'REVIEWER'>('MEMBER');

  async function run(fn: () => Promise<unknown>, fallback: string) {
    setError('');
    try {
      await fn();
      onChanged();
    } catch (e) {
      setError(getErrorMessage(e, fallback));
    }
  }

  function addMilestone(e: FormEvent) {
    e.preventDefault();
    if (!title.trim()) return;
    void run(async () => { await earthApi.addMilestone(mission.id, title.trim(), due || undefined); setTitle(''); setDue(''); }, 'Could not add the milestone.');
  }
  function addMember(e: FormEvent) {
    e.preventDefault();
    if (!username.trim()) return;
    void run(async () => { await earthApi.setMember(mission.id, username.trim(), role); setUsername(''); }, 'Could not update the member.');
  }

  return (
    <div>
      {error ? <Banner text={error} onDismiss={() => setError('')} /> : null}
      {mission.summary ? <p>{mission.summary}</p> : <p className="field-hint">No description yet.</p>}
      <p className="world-card-meta">{mission.kind.toLowerCase()} · {mission.visibility.toLowerCase()} · owner {mission.ownerUsername}{mission.regionText ? ` · ${mission.regionText}` : ''}</p>

      <p className="earth-note" role="note">{detail.integrityNote}</p>

      {manage && NEXT_STATUS[mission.status].length > 0 ? (
        <div className="earth-actions" aria-label="Change status">
          {NEXT_STATUS[mission.status].map(s => (
            <Button key={s} variant="secondary" onClick={() => void run(() => earthApi.setStatus(mission.id, s), 'Could not change the status.')}>Mark as {STATUS_LABEL[s].toLowerCase()}</Button>
          ))}
        </div>
      ) : null}

      <h2>Progress</h2>
      {progress.hasData ? <p aria-label="Milestone progress">{progress.done} of {progress.total} milestones done ({progress.percent}%)</p> : <p className="field-hint">No milestones yet, so there is no progress figure.</p>}
      <ul className="life-list" aria-label="Milestones">
        {milestones.map(m => (
          <li key={m.id}>
            {m.title}{m.dueDate ? ` (due ${m.dueDate})` : ''} · {m.status === 'DONE' ? 'done' : m.overdue ? 'overdue' : 'pending'}
            {manage ? (
              <Button variant="ghost" onClick={() => void run(() => (m.status === 'DONE' ? earthApi.reopenMilestone(mission.id, m.id) : earthApi.completeMilestone(mission.id, m.id)), 'Could not update the milestone.')}>
                {m.status === 'DONE' ? 'Reopen' : 'Mark done'}
              </Button>
            ) : null}
          </li>
        ))}
      </ul>
      {manage ? (
        <form onSubmit={addMilestone} className="world-form" aria-label="Add milestone" noValidate>
          <TextField label="Milestone" value={title} onChange={e => setTitle(e.target.value)} maxLength={160} />
          <TextField label="Due date (optional)" type="date" value={due} onChange={e => setDue(e.target.value)} />
          <Button type="submit" variant="secondary">Add milestone</Button>
        </form>
      ) : null}

      <h2>Impact totals</h2>
      {impactTotals.length === 0 ? <p className="field-hint">No impact figures have been reported.</p> : (
        <table aria-label="Impact totals by status">
          <thead><tr><th>Measure</th><th>Unit</th><th>Status</th><th>Total</th></tr></thead>
          <tbody>
            {impactTotals.map(t => (
              <tr key={`${t.category}|${t.unit}|${t.status}`}>
                <td>{t.category}</td><td>{t.unit}</td>
                <td><span className={`earth-status earth-status-${t.status}`}>{IMPACT_LABEL[t.status]}</span></td>
                <td>{t.total}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      <p className="field-hint">Reported, estimated and verified figures are never added together.</p>

      <h2>People</h2>
      <ul className="life-list" aria-label="Members">
        {members.map(m => <li key={m.userId}>{m.displayName} (@{m.username}) · {m.role.toLowerCase()}</li>)}
      </ul>
      {level === 'OWNER' ? (
        <form onSubmit={addMember} className="world-form" aria-label="Add or change a member" noValidate>
          <TextField label="Username" value={username} onChange={e => setUsername(e.target.value)} maxLength={50} />
          <label className="field-label" htmlFor="member-role">Role</label>
          <select id="member-role" className="input" value={role} onChange={e => setRole(e.target.value as typeof role)}>
            <option value="MEMBER">Member: can add evidence and report impact</option>
            <option value="REVIEWER">Reviewer: can verify other people's figures</option>
            <option value="COORDINATOR">Coordinator: can manage the mission</option>
          </select>
          <Button type="submit" variant="secondary">Save member</Button>
        </form>
      ) : null}
    </div>
  );
}
