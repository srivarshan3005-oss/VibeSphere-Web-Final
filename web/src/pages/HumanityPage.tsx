import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import Dialog from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import TextField from '../components/TextField';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { hmApi, type Dashboard, type SearchResult, type SpaceSummary, type Visibility } from '../lib/humanity/hmApi';
import { hasErrors, KIND_LABEL, validateSpace, type Errors } from '../lib/humanity/rules';
import PageHeader from './PageHeader';

export default function HumanityPage() {
  useDocumentTitle('Humanity Mind');
  const [spaces, setSpaces] = useState<SpaceSummary[] | null>(null);
  const [dash, setDash] = useState<Dashboard | null>(null);
  const [topic, setTopic] = useState('');
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<SearchResult | null>(null);
  const [error, setError] = useState('');
  const [creating, setCreating] = useState(false);

  const load = useCallback(async (t: string) => {
    setError('');
    try {
      const [list, d] = await Promise.all([hmApi.spaces(t), hmApi.dashboard()]);
      setSpaces(list);
      setDash(d);
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load knowledge spaces.'));
    }
  }, []);

  useEffect(() => {
    void load('');
  }, [load]);

  async function search(e: FormEvent) {
    e.preventDefault();
    setError('');
    if (query.trim().length < 2) {
      setResults(null);
      return;
    }
    try {
      setResults(await hmApi.search(query.trim()));
    } catch (err) {
      setError(getErrorMessage(err, 'Search failed.'));
    }
  }

  return (
    <section className="page">
      <PageHeader title="Humanity Mind" subtitle="Shared knowledge spaces: ideas, proposals and discussion, with sources." action={<Button icon="plus" onClick={() => setCreating(true)}>New space</Button>} />

      {dash ? (
        <ul className="life-stats" aria-label="Your Humanity Mind summary">
          <li><strong>{dash.spaces}</strong> spaces you belong to</li>
          <li><strong>{dash.myEntries}</strong> entries by you</li>
          <li><strong>{dash.openProposalsInMySpaces}</strong> open proposals</li>
        </ul>
      ) : null}

      <form className="life-search" onSubmit={search} role="search" aria-label="Search knowledge">
        <label className="visually-hidden" htmlFor="hm-q">Search spaces and entries</label>
        <input id="hm-q" className="input" value={query} onChange={e => setQuery(e.target.value)} placeholder="Search spaces and entries (2+ characters)" maxLength={100} />
        <Button type="submit" variant="secondary">Search</Button>
      </form>
      <form className="life-search" onSubmit={e => { e.preventDefault(); void load(topic.trim()); }} aria-label="Filter by topic">
        <label className="visually-hidden" htmlFor="hm-topic">Filter by topic</label>
        <input id="hm-topic" className="input" value={topic} onChange={e => setTopic(e.target.value)} placeholder="Filter spaces by topic" maxLength={60} />
        <Button type="submit" variant="secondary">Filter</Button>
      </form>

      {error ? <ErrorState message={error} onRetry={() => load(topic.trim())} /> : null}

      {results ? (
        <div aria-label="Search results">
          <h2>Results</h2>
          {results.spaces.length === 0 && results.entries.length === 0 ? <p className="field-hint">Nothing matched.</p> : null}
          <ul className="life-list">
            {results.spaces.map(s => <li key={`s${s.id}`}><Link to={`/humanity/${s.id}`}>Space: {s.title}</Link></li>)}
            {results.entries.map(e => <li key={`e${e.id}`}><Link to={`/humanity/entries/${e.id}`}>{KIND_LABEL[e.kind]}: {e.title}</Link></li>)}
          </ul>
        </div>
      ) : null}

      {!error && spaces === null ? <LoadingState message="Loading spaces…" /> : null}
      {spaces && spaces.length === 0 ? (
        <EmptyState icon="image" title="No spaces yet" message="Start a space to gather ideas and proposals on a topic." action={<Button icon="plus" onClick={() => setCreating(true)}>Create the first space</Button>} />
      ) : null}
      {spaces && spaces.length > 0 ? (
        <ul className="world-list" aria-label="Knowledge spaces">
          {spaces.map(s => (
            <li key={s.id} className="world-card">
              <Link to={`/humanity/${s.id}`} className="world-card-link">
                <h2 className="world-card-title">{s.title}</h2>
                {s.description ? <p className="world-card-desc">{s.description}</p> : null}
                <p className="world-card-meta">{s.topic ? `${s.topic} · ` : ''}{s.visibility.toLowerCase()} · {s.myAccess.toLowerCase()}</p>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}

      <CreateSpaceDialog open={creating} onClose={() => setCreating(false)} />
    </section>
  );
}

function CreateSpaceDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const navigate = useNavigate();
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [topic, setTopic] = useState('');
  const [visibility, setVisibility] = useState<Visibility>('PUBLIC');
  const [errors, setErrors] = useState<Errors<'title' | 'description' | 'topic'>>({});
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = validateSpace({ title, description, topic });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setServerError('');
    try {
      const created = await hmApi.createSpace({ title: title.trim(), description: description.trim() || undefined, topic: topic.trim() || undefined, visibility });
      navigate(`/humanity/${created.id}`);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not create the space.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} title="New knowledge space" onClose={busy ? () => undefined : onClose}>
      <form onSubmit={submit} noValidate className="world-form" aria-label="Create space">
        {serverError ? <Banner text={serverError} /> : null}
        <TextField label="Title" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={160} autoFocus />
        <TextField label="Topic (optional)" value={topic} onChange={e => setTopic(e.target.value)} error={errors.topic} maxLength={60} />
        <TextField label="Description (optional)" multiline rows={3} value={description} onChange={e => setDescription(e.target.value)} error={errors.description} maxLength={4000} />
        <label className="field-label" htmlFor="space-visibility">Visibility</label>
        <select id="space-visibility" className="input" value={visibility} onChange={e => setVisibility(e.target.value as Visibility)}>
          <option value="PUBLIC">Public: any signed-in user can read and contribute</option>
          <option value="SHARED">Shared: only people you add</option>
          <option value="PRIVATE">Private: only people you add (not discoverable)</option>
        </select>
        <div className="dialog-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button type="submit" loading={busy}>Create space</Button>
        </div>
      </form>
    </Dialog>
  );
}
