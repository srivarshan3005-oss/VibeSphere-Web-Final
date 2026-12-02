import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import Dialog from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import TextField from '../components/TextField';
import { getErrorMessage } from '../lib/api';
import { hasErrors, validateWorld, type Errors } from '../lib/worlds/validation';
import { worldsApi, type Visibility, type WorldSummary } from '../lib/worlds/worldsApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import PageHeader from './PageHeader';
import { WorldImport } from '../components/worlds/WorldExchange';

const ACCESS_LABEL: Record<WorldSummary['myAccess'], string> = {
  OWNER: 'Owner',
  EDIT: 'Editor',
  VIEW: 'Viewer',
  NONE: 'No access',
};

export default function WorldsPage() {
  useDocumentTitle('Possibility Worlds');
  const navigate = useNavigate();
  const [worlds, setWorlds] = useState<WorldSummary[] | null>(null);
  const [error, setError] = useState('');
  const [creating, setCreating] = useState(false);

  const load = useCallback(async () => {
    setError('');
    try {
      setWorlds(await worldsApi.list());
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load your worlds.'));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <section className="page">
      <PageHeader
        title="Possibility Worlds"
        subtitle="Model possible futures: assumptions, scenarios, branches and risks."
        action={<Button icon="plus" onClick={() => setCreating(true)}>New world</Button>}
      />

      {error ? <ErrorState message={error} onRetry={load} /> : null}
      {!error && worlds === null ? <LoadingState message="Loading worlds…" /> : null}

      {worlds && worlds.length === 0 ? (
        <EmptyState
          icon="image"
          title="No worlds yet"
          message="Create a world to start mapping assumptions and comparing scenarios."
          action={<Button icon="plus" onClick={() => setCreating(true)}>Create your first world</Button>}
        />
      ) : null}

      {worlds && worlds.length > 0 ? (
        <ul className="world-list" aria-label="Your worlds">
          {worlds.map(w => (
            <li key={w.id} className="world-card">
              <Link to={`/worlds/${w.id}`} className="world-card-link">
                <h2 className="world-card-title">{w.title}</h2>
                {w.description ? <p className="world-card-desc">{w.description}</p> : null}
                <p className="world-card-meta">
                  {ACCESS_LABEL[w.myAccess]} · {w.visibility.toLowerCase()} · v{w.version}
                </p>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}

      <WorldImport onImported={id => navigate(`/worlds/${id}`)} />

      <CreateWorldDialog open={creating} onClose={() => setCreating(false)} />
    </section>
  );
}

function CreateWorldDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const navigate = useNavigate();
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<Visibility>('PRIVATE');
  const [errors, setErrors] = useState<Errors<'title' | 'description' | 'visibility'>>({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = { title, description, visibility };
    const found = validateWorld(v);
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setServerError('');
    try {
      const created = await worldsApi.create({ title: title.trim(), description: description.trim() || undefined, visibility });
      navigate(`/worlds/${created.id}`);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not create the world.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} title="New world" onClose={busy ? () => undefined : onClose}>
      <form onSubmit={submit} noValidate className="world-form" aria-label="Create world">
        {serverError ? <Banner text={serverError} /> : null}
        <TextField label="Title" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={160} autoFocus />
        <TextField label="Description (optional)" multiline rows={3} value={description} onChange={e => setDescription(e.target.value)} error={errors.description} maxLength={4000} />
        <label className="field-label" htmlFor="world-visibility">Visibility</label>
        <select id="world-visibility" className="input" value={visibility} onChange={e => setVisibility(e.target.value as Visibility)} aria-describedby="visibility-hint">
          <option value="PRIVATE">Private: only you and people you add</option>
          <option value="SHARED">Shared: signed-in members you add can read</option>
          <option value="PUBLIC">Public: any signed-in user can read</option>
        </select>
        <p id="visibility-hint" className="field-hint">Only you can change visibility or delete a world.</p>
        {errors.visibility ? <p className="field-error" role="alert">{errors.visibility}</p> : null}
        <div className="dialog-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button type="submit" loading={busy}>Create world</Button>
        </div>
      </form>
    </Dialog>
  );
}
