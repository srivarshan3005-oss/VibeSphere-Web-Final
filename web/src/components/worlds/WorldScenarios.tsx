import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import Banner from '../Banner';
import Button from '../Button';
import { ConfirmDialog } from '../Dialog';
import { EmptyState } from '../States';
import { getErrorMessage } from '../../lib/api';
import { compareScenarios, sensitivity } from '../../lib/worlds/simulation';
import { worldsApi, type ScenarioDto } from '../../lib/worlds/worldsApi';
import { ScenarioEditor } from './ScenarioEditor';
import { parseModel } from './model';
import ScenarioTreeView from './ScenarioTreeView';

type Props = { worldId: number; scenarios: ScenarioDto[]; canEdit: boolean; onChanged: () => void };

export default function WorldScenarios({ worldId, scenarios, canEdit, onChanged }: Props) {
  const [selected, setSelected] = useState<number[]>([]);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<ScenarioDto | null>(null);
  const [deleting, setDeleting] = useState<ScenarioDto | null>(null);
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const toggle = (id: number) =>
    setSelected(s => (s.includes(id) ? s.filter(x => x !== id) : s.length >= 10 ? s : [...s, id]));

  type Comparison =
    | { rows: ReturnType<typeof compareScenarios>; sensitivity: ReturnType<typeof sensitivity> }
    | { error: string };
  const comparison = useMemo((): Comparison | null => {
    const chosen = scenarios.filter(s => selected.includes(s.id));
    if (chosen.length === 0) return null;
    try {
      const inputs = chosen.map(s => ({ name: s.name, model: parseModel(s.modelJson) }));
      return { rows: compareScenarios(inputs), sensitivity: sensitivity(inputs[0].model) };
    } catch (e) {
      return { error: (e as Error).message };
    }
  }, [scenarios, selected]);

  async function remove() {
    if (!deleting) return;
    setBusy(true);
    try {
      await worldsApi.removeScenario(worldId, deleting.id);
      setDeleting(null);
      setSelected(s => s.filter(x => x !== deleting.id));
      onChanged();
    } catch (e) {
      setMessage({ tone: 'error', text: getErrorMessage(e, 'Could not delete the scenario.') });
      setDeleting(null);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="world-section">
      {message ? <Banner text={message.text} tone={message.tone} /> : null}

      <div className="world-row">
        <div className="world-row-text">
          <p className="world-row-title">Alternative branches</p>
          <p className="world-row-meta">Select up to 10 scenarios to compare their simulated outcomes.</p>
        </div>
        {canEdit ? <Button icon="plus" onClick={() => setCreating(true)}>New scenario</Button> : null}
      </div>

      {scenarios.length === 0 ? (
        <EmptyState title="No scenarios" message="A scenario is one possible branch of this world, with its own variables and outcome." />
      ) : (
        <>
          <h2 className="world-card-title">Branch tree</h2>
          <ScenarioTreeView scenarios={scenarios} selected={selected} onToggle={toggle} />
          <ul className="world-list" aria-label="Scenarios" style={{ gridTemplateColumns: '1fr' }}>
            {scenarios.map(s => (
              <li key={s.id} className="world-row">
                <div className="world-row-text">
                  <span className="world-row-title" style={{ display: 'block' }}>{s.name}</span>
                  <span className="world-row-meta" style={{ display: 'block' }}>
                    {s.parentId ? `Branch of scenario ${s.parentId} · ` : 'Root scenario · '}v{s.version}
                  </span>
                </div>
                <div style={{ display: 'flex', gap: 'var(--space-2)', flexWrap: 'wrap' }}>
                  <Link className="link-btn" to={`/worlds/${worldId}/scenarios/${s.id}`}>Open and simulate</Link>
                  {canEdit ? (
                    <>
                      <Button variant="ghost" icon="edit" onClick={() => setEditing(s)}>Edit</Button>
                      <Button variant="ghost" icon="trash" onClick={() => setDeleting(s)}>Delete</Button>
                    </>
                  ) : null}
                </div>
              </li>
            ))}
          </ul>
        </>
      )}

      {comparison && 'error' in comparison ? <Banner text={`Cannot compare: ${comparison.error}`} /> : null}
      {comparison && 'rows' in comparison ? (
        <section className="simulation-result" aria-labelledby="compare-heading">
          <h2 id="compare-heading" className="world-card-title">Comparison</h2>
          <p className="simulation-note">Deterministic outcome of each scenario from its base values and overrides. Simulations, not predictions.</p>
          <table className="world-table">
            <thead><tr><th scope="col">Scenario</th><th scope="col">Outcome</th><th scope="col">Difference from first</th></tr></thead>
            <tbody>
              {comparison.rows.map(r => (
                <tr key={r.name}>
                  <th scope="row">{r.name}</th>
                  <td>{r.outcome.toFixed(2)}</td>
                  <td>{r.deltaFromFirst === 0 ? '—' : (r.deltaFromFirst > 0 ? '+' : '') + r.deltaFromFirst.toFixed(2)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <h3 className="world-card-title">What moves the outcome most (first selected scenario)</h3>
          <ol>
            {comparison.sensitivity.map(s => (
              <li key={s.variable}>{s.variable}: swing of {s.swing.toFixed(2)} across its range</li>
            ))}
          </ol>
        </section>
      ) : null}

      {creating ? (
        <ScenarioEditor
          worldId={worldId}
          scenarios={scenarios}
          onClose={() => setCreating(false)}
          onSaved={() => { setCreating(false); onChanged(); }}
        />
      ) : null}
      {editing ? (
        <ScenarioEditor
          worldId={worldId}
          scenarios={scenarios}
          existing={editing}
          onClose={() => setEditing(null)}
          onSaved={() => { setEditing(null); onChanged(); }}
        />
      ) : null}

      <ConfirmDialog
        open={deleting !== null}
        title="Delete scenario?"
        message={`“${deleting?.name ?? ''}” will be removed. Branches of it will be kept but lose their parent link.`}
        confirmLabel="Delete scenario"
        destructive
        busy={busy}
        onConfirm={remove}
        onCancel={() => setDeleting(null)}
      />
    </div>
  );
}
