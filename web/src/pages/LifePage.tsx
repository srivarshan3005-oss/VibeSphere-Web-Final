import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import Dialog from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import TextField from '../components/TextField';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { lifeApi, type Dashboard, type JourneySummary, type Visibility } from '../lib/life/lifeApi';
import { hasErrors, validateJourney, type Errors } from '../lib/life/rules';
import PageHeader from './PageHeader';

const ACCESS_LABEL: Record<JourneySummary['myAccess'], string> = { OWNER: 'Owner', EDIT: 'Editor', VIEW: 'Viewer', NONE: 'No access' };

export default function LifePage() {
  useDocumentTitle('Life Branch');
  const [journeys, setJourneys] = useState<JourneySummary[] | null>(null);
  const [dash, setDash] = useState<Dashboard | null>(null);
  const [error, setError] = useState('');
  const [creating, setCreating] = useState(false);
  const [query, setQuery] = useState('');
  const [searching, setSearching] = useState(false);

  const load = useCallback(async () => {
    setError('');
    try {
      const [list, d] = await Promise.all([lifeApi.list(), lifeApi.dashboard()]);
      setJourneys(list);
      setDash(d);
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load your journeys.'));
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function search(e: FormEvent) {
    e.preventDefault();
    if (!query.trim()) {
      void load();
      return;
    }
    setSearching(true);
    setError('');
    try {
      setJourneys(await lifeApi.search(query.trim()));
    } catch (err) {
      setError(getErrorMessage(err, 'Search failed.'));
    } finally {
      setSearching(false);
    }
  }

  return (
    <section className="page">
      <PageHeader
        title="Life Branch"
        subtitle="Plan goals, compare alternative paths, track decisions and habits."
        action={<Button icon="plus" onClick={() => setCreating(true)}>New journey</Button>}
      />

      {dash ? (
        <ul className="life-stats" aria-label="Your Life Branch summary">
          <li><strong>{dash.journeys}</strong> journeys</li>
          <li><strong>{dash.openGoals}</strong> open goals</li>
          <li><strong>{dash.achievedGoals}</strong> achieved</li>
          <li><strong>{dash.upcomingMilestones.length}</strong> milestones due in 30 days</li>
        </ul>
      ) : null}

      <form className="life-search" onSubmit={search} role="search" aria-label="Search journeys">
        <label className="visually-hidden" htmlFor="life-q">Search your journeys</label>
        <input id="life-q" className="input" value={query} onChange={e => setQuery(e.target.value)} placeholder="Search your journeys" maxLength={100} />
        <Button type="submit" variant="secondary" loading={searching}>Search</Button>
      </form>

      {error ? <ErrorState message={error} onRetry={load} /> : null}
      {!error && journeys === null ? <LoadingState message="Loading journeys…" /> : null}
      {journeys && journeys.length === 0 ? (
        <EmptyState
          icon="flag"
          title={query ? 'No matching journeys' : 'No journeys yet'}
          message={query ? 'Try a different search.' : 'Create a journey to set goals and explore alternative paths.'}
          action={query ? undefined : <Button icon="plus" onClick={() => setCreating(true)}>Create your first journey</Button>}
        />
      ) : null}

      {journeys && journeys.length > 0 ? (
        <ul className="world-list" aria-label="Your journeys">
          {journeys.map(j => (
            <li key={j.id} className="world-card">
              <Link to={`/life/${j.id}`} className="world-card-link">
                <h2 className="world-card-title">{j.title}</h2>
                {j.description ? <p className="world-card-desc">{j.description}</p> : null}
                <p className="world-card-meta">{ACCESS_LABEL[j.myAccess]} · {j.visibility.toLowerCase()} · {j.status.toLowerCase()}</p>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}

      <CreateJourneyDialog open={creating} onClose={() => setCreating(false)} />
    </section>
  );
}

function CreateJourneyDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const navigate = useNavigate();
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [visibility, setVisibility] = useState<Visibility>('PRIVATE');
  const [errors, setErrors] = useState<Errors<'title' | 'description'>>({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateJourney({ title, description });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setServerError('');
    try {
      const created = await lifeApi.create({ title: title.trim(), description: description.trim() || undefined, visibility });
      navigate(`/life/${created.id}`);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not create the journey.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} title="New journey" onClose={busy ? () => undefined : onClose}>
      <form onSubmit={submit} noValidate className="world-form" aria-label="Create journey">
        {serverError ? <Banner text={serverError} /> : null}
        <TextField label="Title" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={160} autoFocus />
        <TextField label="Description (optional)" multiline rows={3} value={description} onChange={e => setDescription(e.target.value)} error={errors.description} maxLength={4000} />
        <label className="field-label" htmlFor="journey-visibility">Visibility</label>
        <select id="journey-visibility" className="input" value={visibility} onChange={e => setVisibility(e.target.value as Visibility)}>
          <option value="PRIVATE">Private: only you</option>
          <option value="SHARED">Shared: people you add</option>
          <option value="PUBLIC">Public: any signed-in user can read</option>
        </select>
        <p className="field-hint">Private journal entries stay visible only to their author, whatever the visibility.</p>
        <div className="dialog-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button type="submit" loading={busy}>Create journey</Button>
        </div>
      </form>
    </Dialog>
  );
}
