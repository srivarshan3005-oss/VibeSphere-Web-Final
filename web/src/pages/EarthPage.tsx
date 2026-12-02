import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import Dialog from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import TextField from '../components/TextField';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { earthApi, type MissionKind, type MissionSummary, type Visibility } from '../lib/earth/earthApi';
import { hasErrors, STATUS_LABEL, validateMission, type Errors } from '../lib/earth/rules';
import PageHeader from './PageHeader';

export default function EarthPage() {
  useDocumentTitle('Mission Earth');
  const [missions, setMissions] = useState<MissionSummary[] | null>(null);
  const [topic, setTopic] = useState('');
  const [query, setQuery] = useState('');
  const [error, setError] = useState('');
  const [creating, setCreating] = useState(false);

  const load = useCallback(async (t: string, q: string) => {
    setError('');
    try {
      setMissions(await earthApi.missions(t, q));
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load missions.'));
    }
  }, []);

  useEffect(() => {
    void load('', '');
  }, [load]);

  return (
    <section className="page">
      <PageHeader title="Mission Earth" subtitle="Community missions with honest impact reporting: reported, estimated and verified figures are always kept apart." action={<Button icon="plus" onClick={() => setCreating(true)}>New mission</Button>} />

      <form className="life-search" onSubmit={e => { e.preventDefault(); void load(topic.trim(), query.trim()); }} role="search" aria-label="Find missions">
        <label className="visually-hidden" htmlFor="earth-q">Search missions by title</label>
        <input id="earth-q" className="input" value={query} onChange={e => setQuery(e.target.value)} placeholder="Search missions" maxLength={100} />
        <label className="visually-hidden" htmlFor="earth-topic">Filter by topic</label>
        <input id="earth-topic" className="input" value={topic} onChange={e => setTopic(e.target.value)} placeholder="Topic" maxLength={60} />
        <Button type="submit" variant="secondary">Search</Button>
      </form>

      {error ? <ErrorState message={error} onRetry={() => load(topic.trim(), query.trim())} /> : null}
      {!error && missions === null ? <LoadingState message="Loading missions…" /> : null}
      {missions && missions.length === 0 ? (
        <EmptyState icon="image" title="No missions yet" message="Start a mission to organise people around a real-world goal." action={<Button icon="plus" onClick={() => setCreating(true)}>Create the first mission</Button>} />
      ) : null}
      {missions && missions.length > 0 ? (
        <ul className="world-list" aria-label="Missions">
          {missions.map(m => (
            <li key={m.id} className="world-card">
              <Link to={`/earth/${m.id}`} className="world-card-link">
                <h2 className="world-card-title">{m.title}</h2>
                {m.summary ? <p className="world-card-desc">{m.summary}</p> : null}
                <p className="world-card-meta">{STATUS_LABEL[m.status]} · {m.kind.toLowerCase()}{m.topic ? ` · ${m.topic}` : ''}{m.regionText ? ` · ${m.regionText}` : ''} · {m.visibility.toLowerCase()} · by {m.ownerUsername}</p>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}

      <CreateMissionDialog open={creating} onClose={() => setCreating(false)} />
    </section>
  );
}

function CreateMissionDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const navigate = useNavigate();
  const [title, setTitle] = useState('');
  const [summary, setSummary] = useState('');
  const [topic, setTopic] = useState('');
  const [regionText, setRegionText] = useState('');
  const [kind, setKind] = useState<MissionKind>('MISSION');
  const [visibility, setVisibility] = useState<Visibility>('PUBLIC');
  const [errors, setErrors] = useState<Errors<'title' | 'summary' | 'topic' | 'regionText'>>({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateMission({ title, summary, topic, regionText });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setServerError('');
    try {
      const created = await earthApi.create({ title: title.trim(), summary: summary.trim() || undefined, topic: topic.trim() || undefined, regionText: regionText.trim() || undefined, kind, visibility });
      navigate(`/earth/${created.id}`);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not create the mission.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} title="Start a mission" onClose={busy ? () => undefined : onClose}>
      <form onSubmit={submit} noValidate className="world-form" aria-label="Create mission">
        {serverError ? <Banner text={serverError} /> : null}
        <TextField label="Title" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={160} autoFocus />
        <TextField label="Summary (optional)" multiline rows={3} value={summary} onChange={e => setSummary(e.target.value)} error={errors.summary} maxLength={4000} />
        <TextField label="Topic (optional)" value={topic} onChange={e => setTopic(e.target.value)} error={errors.topic} maxLength={60} />
        <TextField label="Region (optional, text)" value={regionText} onChange={e => setRegionText(e.target.value)} error={errors.regionText} maxLength={120} />
        <label className="field-label" htmlFor="mission-kind">Kind</label>
        <select id="mission-kind" className="input" value={kind} onChange={e => setKind(e.target.value as MissionKind)}>
          <option value="MISSION">Mission</option>
          <option value="INITIATIVE">Initiative</option>
          <option value="RESTORATION">Restoration project</option>
        </select>
        <label className="field-label" htmlFor="mission-visibility">Visibility</label>
        <select id="mission-visibility" className="input" value={visibility} onChange={e => setVisibility(e.target.value as Visibility)}>
          <option value="PUBLIC">Public: any signed-in user can read, discuss and join</option>
          <option value="SHARED">Shared: only people you add</option>
          <option value="PRIVATE">Private: only people you add (not discoverable)</option>
        </select>
        <div className="dialog-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button type="submit" loading={busy}>Create mission</Button>
        </div>
      </form>
    </Dialog>
  );
}
