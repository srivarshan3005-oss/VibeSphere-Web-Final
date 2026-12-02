import { useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { hasErrors, validateWorld, type Errors } from '../../lib/worlds/validation';
import { worldsApi, type MemberDto, type Visibility, type WorldSummary } from '../../lib/worlds/worldsApi';

type Props = { world: WorldSummary; members: MemberDto[]; canEdit: boolean; isOwner: boolean; onChanged: () => void };

export default function WorldOverview({ world, members, canEdit, isOwner, onChanged }: Props) {
  return (
    <div className="world-section">
      {canEdit ? <EditWorld world={world} onChanged={onChanged} isOwner={isOwner} /> : (
        <div className="world-row">
          <div className="world-row-text">
            <p className="world-row-title">{world.title}</p>
            <p className="world-row-meta">{world.description ?? 'No description.'}</p>
          </div>
        </div>
      )}
      {isOwner ? <Members worldId={world.id} members={members} onChanged={onChanged} /> : null}
      {!isOwner && members.length > 0 ? (
        <p className="simulation-note">Members: {members.map(m => m.displayName ?? m.username ?? 'Unknown').join(', ')}</p>
      ) : null}
    </div>
  );
}

function EditWorld({ world, onChanged, isOwner }: { world: WorldSummary; onChanged: () => void; isOwner: boolean }) {
  const [title, setTitle] = useState(world.title);
  const [description, setDescription] = useState(world.description ?? '');
  const [visibility, setVisibility] = useState<Visibility>(world.visibility);
  const [errors, setErrors] = useState<Errors<'title' | 'description' | 'visibility'>>({});
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  async function save(e: FormEvent) {
    e.preventDefault();
    const found = validateWorld({ title, description, visibility });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setMessage(null);
    try {
      await worldsApi.update(world.id, {
        title: title.trim(),
        description: description.trim() || undefined,
        ...(isOwner ? { visibility } : {}),
      });
      setMessage({ tone: 'info', text: 'Saved.' });
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not save the world.') });
    } finally {
      setBusy(false);
    }
  }

  return (
    <form onSubmit={save} noValidate className="world-form" aria-label="Edit world">
      {message ? <Banner text={message.text} tone={message.tone} /> : null}
      <TextField label="Title" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={160} />
      <TextField label="Description" multiline rows={4} value={description} onChange={e => setDescription(e.target.value)} error={errors.description} maxLength={4000} />
      {isOwner ? (
        <>
          <label className="field-label" htmlFor="edit-visibility">Visibility</label>
          <select id="edit-visibility" className="input" value={visibility} onChange={e => setVisibility(e.target.value as Visibility)}>
            <option value="PRIVATE">Private</option>
            <option value="SHARED">Shared</option>
            <option value="PUBLIC">Public</option>
          </select>
        </>
      ) : null}
      <div>
        <Button type="submit" loading={busy}>Save changes</Button>
      </div>
    </form>
  );
}

function Members({ worldId, members, onChanged }: { worldId: number; members: MemberDto[]; onChanged: () => void }) {
  const [userId, setUserId] = useState('');
  const [role, setRole] = useState<'VIEWER' | 'EDITOR'>('VIEWER');
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  async function add(e: FormEvent) {
    e.preventDefault();
    const id = Number(userId);
    if (!Number.isInteger(id) || id <= 0) {
      setMessage({ tone: 'error', text: 'Enter the numeric user id of the person to add.' });
      return;
    }
    setBusy(true);
    setMessage(null);
    try {
      await worldsApi.addMember(worldId, id, role);
      setUserId('');
      setMessage({ tone: 'info', text: 'Member added.' });
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not add that member.') });
    } finally {
      setBusy(false);
    }
  }

  async function remove(uid: number) {
    setMessage(null);
    try {
      await worldsApi.removeMember(worldId, uid);
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not remove that member.') });
    }
  }

  return (
    <section aria-labelledby="members-heading" className="world-section">
      <h2 id="members-heading" className="world-card-title">Collaborators</h2>
      {message ? <Banner text={message.text} tone={message.tone} /> : null}
      {members.length === 0 ? <p className="simulation-note">No collaborators yet.</p> : null}
      {members.map(m => (
        <div key={m.userId} className="world-row">
          <div className="world-row-text">
            <p className="world-row-title">{m.displayName ?? 'Unknown user'}</p>
            <p className="world-row-meta">@{m.username ?? 'unknown'} · {m.role === 'EDITOR' ? 'Editor' : 'Viewer'}</p>
          </div>
          <Button variant="ghost" icon="trash" onClick={() => remove(m.userId)} aria-label={`Remove ${m.displayName ?? 'member'}`}>Remove</Button>
        </div>
      ))}
      <form onSubmit={add} className="world-form" aria-label="Add collaborator">
        <label className="field-label" htmlFor="member-user">User id</label>
        <input id="member-user" className="input" inputMode="numeric" value={userId} onChange={e => setUserId(e.target.value)} />
        <label className="field-label" htmlFor="member-role">Role</label>
        <select id="member-role" className="input" value={role} onChange={e => setRole(e.target.value as 'VIEWER' | 'EDITOR')}>
          <option value="VIEWER">Viewer: can read</option>
          <option value="EDITOR">Editor: can change scenarios, items and evidence</option>
        </select>
        <div><Button type="submit" variant="secondary" loading={busy}>Add collaborator</Button></div>
      </form>
    </section>
  );
}
