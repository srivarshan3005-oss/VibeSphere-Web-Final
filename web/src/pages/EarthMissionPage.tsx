import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useAuth } from '../auth/authContext';
import Banner from '../components/Banner';
import Button from '../components/Button';
import { ConfirmDialog } from '../components/Dialog';
import { ErrorState, LoadingState } from '../components/States';
import MissionEvidence from '../components/earth/MissionEvidence';
import MissionImpact from '../components/earth/MissionImpact';
import MissionOverview from '../components/earth/MissionOverview';
import MissionUpdates from '../components/earth/MissionUpdates';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { getErrorMessage } from '../lib/api';
import { earthApi, type MissionDetail } from '../lib/earth/earthApi';
import { STATUS_LABEL } from '../lib/earth/rules';
import PageHeader from './PageHeader';

type Tab = 'overview' | 'updates' | 'evidence' | 'impact';
const TABS: { id: Tab; label: string }[] = [
  { id: 'overview', label: 'Overview' },
  { id: 'updates', label: 'Updates' },
  { id: 'evidence', label: 'Evidence' },
  { id: 'impact', label: 'Impact' },
];

export default function EarthMissionPage() {
  const { missionId } = useParams();
  const id = Number(missionId);
  const navigate = useNavigate();
  const { user } = useAuth();
  const [data, setData] = useState<MissionDetail | null>(null);
  const [error, setError] = useState('');
  const [notFound, setNotFound] = useState(false);
  const [tab, setTab] = useState<Tab>('overview');
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [actionError, setActionError] = useState('');
  useDocumentTitle(data ? data.mission.title : 'Mission');

  const load = useCallback(async () => {
    setError('');
    try {
      setData(await earthApi.mission(id));
    } catch (e) {
      const status = (e as { response?: { status?: number } }).response?.status;
      if (status === 404) setNotFound(true);
      else setError(getErrorMessage(e, 'Could not load this mission.'));
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  if (notFound) return <section className="page"><ErrorState message="This mission does not exist or you do not have access to it." /><p><Link to="/earth">Back to missions</Link></p></section>;
  if (error) return <section className="page"><ErrorState message={error} onRetry={load} /></section>;
  if (!data || !user) return <section className="page"><LoadingState message="Loading mission…" /></section>;

  const { mission } = data;
  const level = mission.myLevel;

  async function act(fn: () => Promise<unknown>, fallback: string) {
    setActionError('');
    try {
      await fn();
      await load();
    } catch (e) {
      setActionError(getErrorMessage(e, fallback));
    }
  }

  const action = level === 'READER'
    ? <Button onClick={() => void act(() => earthApi.join(id), 'Could not join.')}>Join mission</Button>
    : level === 'OWNER' ? <Button variant="ghost" onClick={() => setConfirmDelete(true)}>Delete</Button>
      : <Button variant="ghost" onClick={() => void act(() => earthApi.leave(id), 'Could not leave.')}>Leave</Button>;

  return (
    <section className="page">
      <PageHeader title={mission.title} subtitle={`${STATUS_LABEL[mission.status]} · ${mission.topic ?? 'no topic'}`} action={action} />
      {actionError ? <Banner text={actionError} onDismiss={() => setActionError('')} /> : null}
      <div role="tablist" aria-label="Mission sections" className="world-tabs">
        {TABS.map(t => (
          <button key={t.id} type="button" role="tab" id={`tab-${t.id}`} aria-selected={tab === t.id} aria-controls={`panel-${t.id}`} className="world-tab" onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </div>
      <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className="world-section">
        {tab === 'overview' ? <MissionOverview detail={data} onChanged={load} /> : null}
        {tab === 'updates' ? <MissionUpdates missionId={id} level={level} userId={user.id} /> : null}
        {tab === 'evidence' ? <MissionEvidence missionId={id} level={level} userId={user.id} /> : null}
        {tab === 'impact' ? <MissionImpact missionId={id} level={level} userId={user.id} /> : null}
      </div>
      <p className="simulation-note"><Link to="/earth">Back to all missions</Link></p>
      <ConfirmDialog open={confirmDelete} title="Delete this mission?" message="The mission will be hidden from everyone. Only the owner can do this." confirmLabel="Delete" onCancel={() => setConfirmDelete(false)} onConfirm={() => { setConfirmDelete(false); void earthApi.remove(id).then(() => navigate('/earth')).catch(e => setActionError(getErrorMessage(e, 'Could not delete.'))); }} />
    </section>
  );
}
