import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import { ConfirmDialog } from '../components/Dialog';
import { EmptyState, ErrorState, LoadingState } from '../components/States';
import { getErrorMessage } from '../lib/api';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { worldsApi, type WorldDetail } from '../lib/worlds/worldsApi';
import PageHeader from './PageHeader';
import WorldOverview from '../components/worlds/WorldOverview';
import WorldScenarios from '../components/worlds/WorldScenarios';
import WorldItems from '../components/worlds/WorldItems';
import WorldEvidence from '../components/worlds/WorldEvidence';
import WorldHistory from '../components/worlds/WorldHistory';
import { WorldExport } from '../components/worlds/WorldExchange';

type Tab = 'overview' | 'scenarios' | 'items' | 'evidence' | 'history';
const TABS: { id: Tab; label: string }[] = [
  { id: 'overview', label: 'Overview' },
  { id: 'scenarios', label: 'Scenarios' },
  { id: 'items', label: 'Assumptions & risks' },
  { id: 'evidence', label: 'Evidence' },
  { id: 'history', label: 'History' },
];

export default function WorldDetailPage() {
  const { worldId } = useParams();
  const id = Number(worldId);
  const navigate = useNavigate();
  const [data, setData] = useState<WorldDetail | null>(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState<Tab>('overview');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');

  useDocumentTitle(data?.world.title ?? 'World');

  const load = useCallback(async () => {
    if (!Number.isInteger(id) || id <= 0) {
      setError('This world does not exist.');
      return;
    }
    setError('');
    try {
      setData(await worldsApi.get(id));
    } catch (e) {
      const status = (e as { response?: { status?: number } })?.response?.status;
      setError(status === 404 ? 'This world does not exist or you do not have access to it.' : getErrorMessage(e, 'Could not load this world.'));
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  async function deleteWorld() {
    setBusy(true);
    try {
      await worldsApi.remove(id);
      navigate('/worlds', { replace: true });
    } catch (e) {
      setNotice(getErrorMessage(e, 'Could not delete the world.'));
      setConfirmDelete(false);
    } finally {
      setBusy(false);
    }
  }

  if (error) return <section className="page"><ErrorState message={error} onRetry={load} /></section>;
  if (!data) return <section className="page"><LoadingState message="Loading world…" /></section>;

  const world = data.world;
  const canEdit = world.myAccess === 'OWNER' || world.myAccess === 'EDIT';
  const isOwner = world.myAccess === 'OWNER';

  return (
    <section className="page">
      <PageHeader
        back
        title={world.title}
        subtitle={`${world.visibility.toLowerCase()} · v${world.version} · owned by ${world.ownerName}`}
        action={isOwner ? <Button variant="danger" icon="trash" onClick={() => setConfirmDelete(true)}>Delete</Button> : undefined}
      />

      {notice ? <Banner text={notice} /> : null}

      <div role="tablist" aria-label="World sections" className="world-tabs">
        {TABS.map(t => (
          <button
            key={t.id}
            role="tab"
            type="button"
            id={`tab-${t.id}`}
            aria-selected={tab === t.id}
            aria-controls={`panel-${t.id}`}
            tabIndex={tab === t.id ? 0 : -1}
            className="world-tab"
            onClick={() => setTab(t.id)}
            onKeyDown={e => {
              const idx = TABS.findIndex(x => x.id === tab);
              if (e.key === 'ArrowRight') setTab(TABS[(idx + 1) % TABS.length].id);
              if (e.key === 'ArrowLeft') setTab(TABS[(idx - 1 + TABS.length) % TABS.length].id);
            }}
          >
            {t.label}
          </button>
        ))}
      </div>

      <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className="world-section">
        {tab === 'overview' ? (
          <>
            <WorldOverview world={world} members={data.members} canEdit={canEdit} isOwner={isOwner} onChanged={load} />
            <WorldExport world={world} scenarios={data.scenarios} items={data.items} evidence={data.evidence} />
          </>
        ) : null}
        {tab === 'scenarios' ? (
          data.scenarios.length === 0 && !canEdit ? (
            <EmptyState title="No scenarios yet" message="The owner or an editor has not added scenarios to this world." />
          ) : (
            <WorldScenarios worldId={id} scenarios={data.scenarios} canEdit={canEdit} onChanged={load} />
          )
        ) : null}
        {tab === 'items' ? <WorldItems worldId={id} items={data.items} canEdit={canEdit} onChanged={load} /> : null}
        {tab === 'evidence' ? (
          <WorldEvidence worldId={id} evidence={data.evidence} items={data.items} scenarios={data.scenarios} canEdit={canEdit} onChanged={load} />
        ) : null}
        {tab === 'history' ? <WorldHistory worldId={id} /> : null}
      </div>

      <p className="simulation-note">
        <Link to="/worlds">Back to all worlds</Link>
      </p>

      <ConfirmDialog
        open={confirmDelete}
        title="Delete this world?"
        message="The world, its scenarios, items and evidence will be hidden from everyone. Only the owner can do this."
        confirmLabel="Delete world"
        destructive
        busy={busy}
        onConfirm={deleteWorld}
        onCancel={() => setConfirmDelete(false)}
      />
    </section>
  );
}
