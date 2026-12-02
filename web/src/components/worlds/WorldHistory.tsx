import { useEffect, useState } from 'react';
import { EmptyState, ErrorState, LoadingState } from '../States';
import { getErrorMessage } from '../../lib/api';
import { diffSnapshots } from '../../lib/worlds/versionDiff';
import { worldsApi, type VersionDto } from '../../lib/worlds/worldsApi';

/** Version history of the world, with a comparison of any two versions. */
export default function WorldHistory({ worldId }: { worldId: number }) {
  const [versions, setVersions] = useState<VersionDto[] | null>(null);
  const [error, setError] = useState('');
  const [left, setLeft] = useState<number | null>(null);
  const [right, setRight] = useState<number | null>(null);

  useEffect(() => {
    let live = true;
    worldsApi.versions(worldId)
      .then(v => {
        if (!live) return;
        setVersions(v);
        if (v.length >= 2) { setLeft(v[1].version); setRight(v[0].version); }
      })
      .catch(e => { if (live) setError(getErrorMessage(e, 'Could not load the history.')); });
    return () => { live = false; };
  }, [worldId]);

  if (error) return <ErrorState message={error} />;
  if (!versions) return <LoadingState message="Loading history…" />;
  if (versions.length === 0) return <EmptyState title="No history yet" />;

  const a = versions.find(v => v.version === left);
  const b = versions.find(v => v.version === right);
  const changes = a && b ? diffSnapshots(a.snapshot, b.snapshot) : [];

  return (
    <div className="world-section">
      {versions.length >= 2 ? (
        <section aria-labelledby="compare-versions" className="simulation-result">
          <h2 id="compare-versions" className="world-card-title">Compare two versions</h2>
          <div style={{ display: 'flex', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
            <label>
              <span className="field-label">Earlier</span>
              <select className="input" value={left ?? ''} onChange={e => setLeft(Number(e.target.value))}>
                {versions.map(v => <option key={v.version} value={v.version}>Version {v.version}</option>)}
              </select>
            </label>
            <label>
              <span className="field-label">Later</span>
              <select className="input" value={right ?? ''} onChange={e => setRight(Number(e.target.value))}>
                {versions.map(v => <option key={v.version} value={v.version}>Version {v.version}</option>)}
              </select>
            </label>
          </div>
          {a && b ? (
            changes.length === 0 ? <p className="simulation-note">No differences recorded between these versions.</p> : (
              <table className="world-table">
                <thead><tr><th scope="col">Field</th><th scope="col">Earlier</th><th scope="col">Later</th></tr></thead>
                <tbody>
                  {changes.map(c => (
                    <tr key={c.field}>
                      <th scope="row">{c.field}</th>
                      <td>{format(c.before)}</td>
                      <td>{format(c.after)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )
          ) : null}
        </section>
      ) : null}

      <ol className="world-list" aria-label="Version history" style={{ gridTemplateColumns: '1fr' }}>
        {versions.map(v => (
          <li key={v.version} className="world-row">
            <div className="world-row-text">
              <p className="world-row-title">Version {v.version}</p>
              <p className="world-row-meta">{new Date(v.createdAt).toLocaleString()}</p>
              <p className="world-row-meta">{describe(v.snapshot)}</p>
            </div>
          </li>
        ))}
      </ol>
    </div>
  );
}

function format(v: unknown): string {
  if (v === undefined) return '—';
  return typeof v === 'string' ? v : JSON.stringify(v);
}

function describe(snapshot: string): string {
  const s = parseSnapshotLabel(snapshot);
  switch (s.event) {
    case 'created': return `World created${s.title ? `: ${s.title}` : ''}`;
    case 'updated': return `World updated${s.title ? `: ${s.title}` : ''}`;
    case 'deleted': return 'World deleted';
    case 'scenario_created': return `Scenario added${s.name ? `: ${s.name}` : ''}`;
    case 'scenario_updated': return 'Scenario changed';
    case 'scenario_deleted': return 'Scenario removed';
    case 'member': return 'Collaborator changed';
    case 'member_removed': return 'Collaborator removed';
    default: return 'Change recorded';
  }
}

function parseSnapshotLabel(snapshot: string): { event?: string; title?: string; name?: string } {
  try {
    return JSON.parse(snapshot) as { event?: string; title?: string; name?: string };
  } catch {
    return {};
  }
}
