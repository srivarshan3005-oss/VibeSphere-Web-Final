import { useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import Dialog from '../Dialog';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { simulate, type ScenarioModel, type Variable } from '../../lib/worlds/simulation';
import { worldsApi, type ScenarioDto } from '../../lib/worlds/worldsApi';
import { emptyModel, newVariable, parseModel } from './model';

type Props = {
  worldId: number;
  scenarios: ScenarioDto[];
  existing?: ScenarioDto;
  onClose: () => void;
  onSaved: () => void;
};

const KEY_RE = /^[a-z][a-z0-9_]{0,39}$/;

/**
 * Edit a scenario's variables, dependencies, outcome weights and overrides. Every change is checked by the
 * same simulation core that runs the results, so a scenario that is saved can always be simulated.
 */
export function ScenarioEditor({ worldId, scenarios, existing, onClose, onSaved }: Props) {
  const initial: { model: ScenarioModel; error: string } = existing ? safeParse(existing.modelJson) : { model: emptyModel(), error: '' };
  const [name, setName] = useState(existing?.name ?? '');
  const [description, setDescription] = useState(existing?.description ?? '');
  const [parentId, setParentId] = useState<string>(existing?.parentId ? String(existing.parentId) : '');
  const [model, setModel] = useState<ScenarioModel>(initial.model);
  const [modelError, setModelError] = useState(initial.error);
  const [nameError, setNameError] = useState('');
  const [serverError, setServerError] = useState('');
  const [busy, setBusy] = useState(false);

  const otherScenarios = scenarios.filter(s => s.id !== existing?.id);

  function setVar(i: number, patch: Partial<Variable>) {
    setModel(m => ({ ...m, variables: m.variables.map((v, j) => (j === i ? { ...v, ...patch } : v)) }));
  }
  function addVar() {
    setModel(m => ({ ...m, variables: [...m.variables, newVariable(`variable_${m.variables.length + 1}`)] }));
  }
  function removeVar(i: number) {
    setModel(m => {
      const removed = m.variables[i]?.key;
      return {
        ...m,
        variables: m.variables.filter((_, j) => j !== i),
        dependencies: m.dependencies.filter(d => d.from !== removed && d.to !== removed),
        outcome: m.outcome.filter(t => t.variable !== removed),
        overrides: Object.fromEntries(Object.entries(m.overrides).filter(([k]) => k !== removed)),
      };
    });
  }

  function previewCheck(): string {
    try {
      simulate(model, { runs: 50, seed: 1 });
      return '';
    } catch (e) {
      return (e as Error).message;
    }
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    setServerError('');
    const trimmed = name.trim();
    setNameError(!trimmed ? 'Name the scenario.' : trimmed.length > 120 ? 'Keep the name to 120 characters.' : '');
    const problem = previewCheck();
    setModelError(problem);
    if (!trimmed || trimmed.length > 120 || problem) return;

    const modelJson = JSON.stringify(model);
    setBusy(true);
    try {
      const body = {
        name: trimmed,
        description: description.trim() || undefined,
        parentId: parentId ? Number(parentId) : null,
        modelJson,
      };
      if (existing) await worldsApi.updateScenario(worldId, existing.id, body);
      else await worldsApi.createScenario(worldId, body);
      onSaved();
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not save the scenario.'));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open title={existing ? 'Edit scenario' : 'New scenario'} onClose={busy ? () => undefined : onClose} wide>
      <form onSubmit={submit} noValidate className="world-form" aria-label="Scenario editor">
        {serverError ? <Banner text={serverError} /> : null}
        {modelError ? <Banner text={`Model: ${modelError}`} /> : null}
        <TextField label="Name" value={name} onChange={e => setName(e.target.value)} error={nameError} maxLength={120} autoFocus />
        <TextField label="Description (optional)" multiline rows={2} value={description} onChange={e => setDescription(e.target.value)} maxLength={2000} />

        <label className="field-label" htmlFor="parent-scenario">Branches from</label>
        <select id="parent-scenario" className="input" value={parentId} onChange={e => setParentId(e.target.value)}>
          <option value="">None (root scenario)</option>
          {otherScenarios.map(s => <option key={s.id} value={s.id}>{s.name}</option>)}
        </select>

        <fieldset className="world-form">
          <legend className="field-label">Variables (each has a low, base and high value)</legend>
          {model.variables.map((v, i) => (
            <div key={i} className="world-row" style={{ alignItems: 'flex-end' }}>
              <label className="world-row-text">
                <span className="field-label">Key</span>
                <input className="input" value={v.key} aria-invalid={!KEY_RE.test(v.key)}
                  onChange={e => setVar(i, { key: e.target.value })} />
              </label>
              {(['low', 'base', 'high'] as const).map(f => (
                <label key={f}>
                  <span className="field-label">{f}</span>
                  <input className="input" type="number" value={v[f]} aria-label={`${v.key} ${f}`}
                    onChange={e => setVar(i, { [f]: Number(e.target.value) } as Partial<Variable>)} />
                </label>
              ))}
              <Button variant="ghost" icon="trash" onClick={() => removeVar(i)} aria-label={`Remove variable ${v.key}`}>Remove</Button>
            </div>
          ))}
          <div><Button variant="secondary" icon="plus" onClick={addVar}>Add variable</Button></div>
        </fieldset>

        <fieldset className="world-form">
          <legend className="field-label">Outcome: weighted sum of variables</legend>
          {model.variables.length === 0 ? <p className="simulation-note">Add variables first.</p> : null}
          {model.variables.map(v => {
            const term = model.outcome.find(t => t.variable === v.key);
            return (
              <label key={v.key} className="world-row-text" style={{ display: 'flex', gap: 'var(--space-2)', alignItems: 'center' }}>
                <span style={{ minWidth: '10rem' }}>{v.key} weight</span>
                <input className="input" type="number" value={term?.weight ?? 0} aria-label={`${v.key} outcome weight`}
                  onChange={e => {
                    const w = Number(e.target.value);
                    setModel(m => ({
                      ...m,
                      outcome: m.outcome.some(t => t.variable === v.key)
                        ? m.outcome.map(t => (t.variable === v.key ? { ...t, weight: w } : t))
                        : [...m.outcome, { variable: v.key, weight: w }],
                    }));
                  }} />
              </label>
            );
          })}
        </fieldset>

        <fieldset className="world-form">
          <legend className="field-label">Fixed values (overrides, held constant during simulation)</legend>
          {model.variables.map(v => {
            const has = Object.prototype.hasOwnProperty.call(model.overrides, v.key);
            return (
              <div key={v.key} className="world-row" style={{ alignItems: 'center' }}>
                <label className="world-row-text" style={{ display: 'flex', gap: 'var(--space-2)', alignItems: 'center' }}>
                  <input type="checkbox" checked={has} onChange={e => setModel(m => {
                    const o = { ...m.overrides };
                    if (e.target.checked) o[v.key] = v.base; else delete o[v.key];
                    return { ...m, overrides: o };
                  })} aria-label={`Fix ${v.key}`} />
                  {v.key}
                </label>
                {has ? (
                  <input className="input" type="number" value={model.overrides[v.key]} aria-label={`${v.key} fixed value`}
                    onChange={e => setModel(m => ({ ...m, overrides: { ...m.overrides, [v.key]: Number(e.target.value) } }))} />
                ) : null}
              </div>
            );
          })}
        </fieldset>

        <fieldset className="world-form">
          <legend className="field-label">Dependencies (from → to, linear, relative to base)</legend>
          {model.dependencies.map((d, i) => (
            <div key={i} className="world-row" style={{ alignItems: 'flex-end' }}>
              <DepSelect label="From" value={d.from} keys={model.variables.map(v => v.key)} onChange={val => setDep(i, { from: val })} />
              <DepSelect label="To" value={d.to} keys={model.variables.map(v => v.key)} onChange={val => setDep(i, { to: val })} />
              <label>
                <span className="field-label">Weight</span>
                <input className="input" type="number" value={d.weight} aria-label={`Dependency ${i + 1} weight`}
                  onChange={e => setDep(i, { weight: Number(e.target.value) })} />
              </label>
              <Button variant="ghost" icon="trash" onClick={() => setModel(m => ({ ...m, dependencies: m.dependencies.filter((_, j) => j !== i) }))} aria-label={`Remove dependency ${i + 1}`}>Remove</Button>
            </div>
          ))}
          <div>
            <Button variant="secondary" icon="plus" disabled={model.variables.length < 2}
              onClick={() => setModel(m => ({ ...m, dependencies: [...m.dependencies, { from: m.variables[0].key, to: m.variables[1].key, weight: 1 }] }))}>
              Add dependency
            </Button>
          </div>
        </fieldset>

        <div className="dialog-actions">
          <Button variant="ghost" onClick={onClose} disabled={busy}>Cancel</Button>
          <Button type="submit" loading={busy}>{existing ? 'Save scenario' : 'Create scenario'}</Button>
        </div>
      </form>
    </Dialog>
  );

  function setDep(i: number, patch: Partial<ScenarioModel['dependencies'][number]>) {
    setModel(m => ({ ...m, dependencies: m.dependencies.map((d, j) => (j === i ? { ...d, ...patch } : d)) }));
  }
}

function DepSelect({ label, value, keys, onChange }: { label: string; value: string; keys: string[]; onChange: (v: string) => void }) {
  return (
    <label>
      <span className="field-label">{label}</span>
      <select className="input" value={value} onChange={e => onChange(e.target.value)} aria-label={`Dependency ${label.toLowerCase()}`}>
        {keys.map(k => <option key={k} value={k}>{k}</option>)}
      </select>
    </label>
  );
}

function safeParse(json: string): { model: ScenarioModel; error: string } {
  try {
    return { model: parseModel(json), error: '' };
  } catch (e) {
    return { model: emptyModel(), error: (e as Error).message };
  }
}
