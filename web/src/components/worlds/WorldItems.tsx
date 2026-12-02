import { useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import TextField from '../TextField';
import { EmptyState } from '../States';
import { getErrorMessage } from '../../lib/api';
import { hasErrors, validateItem, type Errors } from '../../lib/worlds/validation';
import { worldsApi, type ItemDto, type ItemKind } from '../../lib/worlds/worldsApi';

const KIND_LABEL: Record<ItemKind, string> = {
  ASSUMPTION: 'Assumption',
  CONSTRAINT: 'Constraint',
  RISK: 'Risk',
  UNCERTAINTY: 'Uncertainty',
  OPPORTUNITY: 'Opportunity',
};

type Props = { worldId: number; items: ItemDto[]; canEdit: boolean; onChanged: () => void };
type ItemErrors = Errors<'kind' | 'title' | 'detail' | 'probability' | 'impact'>;

/** Assumptions, constraints, risks, uncertainties and opportunities. Risk score = probability x impact. */
export default function WorldItems({ worldId, items, canEdit, onChanged }: Props) {
  const [kind, setKind] = useState<ItemKind>('ASSUMPTION');
  const [title, setTitle] = useState('');
  const [detail, setDetail] = useState('');
  const [probability, setProbability] = useState('');
  const [impact, setImpact] = useState('');
  const [errors, setErrors] = useState<ItemErrors>({});
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  async function add(e: FormEvent) {
    e.preventDefault();
    const found = validateItem({ kind, title, detail, probability, impact });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setMessage(null);
    try {
      await worldsApi.addItem(worldId, {
        kind,
        title: title.trim(),
        detail: detail.trim() || undefined,
        probability: probability === '' ? undefined : Number(probability),
        impact: impact === '' ? undefined : Number(impact),
      });
      setTitle(''); setDetail(''); setProbability(''); setImpact('');
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not add that item.') });
    } finally {
      setBusy(false);
    }
  }

  async function remove(id: number) {
    setMessage(null);
    try {
      await worldsApi.removeItem(worldId, id);
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not remove that item.') });
    }
  }

  const risks = items.filter(i => i.riskScore !== null).sort((a, b) => (b.riskScore ?? 0) - (a.riskScore ?? 0));

  return (
    <div className="world-section">
      {message ? <Banner text={message.text} tone={message.tone} /> : null}

      {canEdit ? (
        <form onSubmit={add} noValidate className="world-form" aria-label="Add item">
          <label className="field-label" htmlFor="item-kind">Type</label>
          <select id="item-kind" className="input" value={kind} onChange={e => setKind(e.target.value as ItemKind)}>
            {(Object.keys(KIND_LABEL) as ItemKind[]).map(k => <option key={k} value={k}>{KIND_LABEL[k]}</option>)}
          </select>
          <TextField label="Description" value={title} onChange={e => setTitle(e.target.value)} error={errors.title} maxLength={200} />
          <TextField label="Detail (optional)" multiline rows={2} value={detail} onChange={e => setDetail(e.target.value)} error={errors.detail} maxLength={2000} />
          <div style={{ display: 'flex', gap: 'var(--space-3)', flexWrap: 'wrap' }}>
            <TextField label="Probability (0 to 1, optional)" inputMode="decimal" value={probability} onChange={e => setProbability(e.target.value)} error={errors.probability} />
            <TextField label="Impact (1 to 5, optional)" inputMode="numeric" value={impact} onChange={e => setImpact(e.target.value)} error={errors.impact} />
          </div>
          <div><Button type="submit" icon="plus" loading={busy}>Add item</Button></div>
        </form>
      ) : null}

      {risks.length > 0 ? (
        <section aria-labelledby="risk-heading">
          <h2 id="risk-heading" className="world-card-title">Risk ranking</h2>
          <p className="simulation-note">Score = probability × impact, using your own estimates. Higher scores need attention first.</p>
          <ol>
            {risks.map(r => (
              <li key={r.id}>{r.title}: {(r.riskScore ?? 0).toFixed(2)}</li>
            ))}
          </ol>
        </section>
      ) : null}

      {items.length === 0 ? <EmptyState title="Nothing recorded yet" message="Record the assumptions and risks this world depends on." /> : (
        <ul className="world-list" aria-label="Assumptions, constraints, risks and opportunities" style={{ gridTemplateColumns: '1fr' }}>
          {items.map(i => (
            <li key={i.id} className="world-row">
              <div className="world-row-text">
                <p className="world-row-title">
                  <span className={`world-badge ${i.kind === 'RISK' ? 'world-badge-risk' : i.kind === 'OPPORTUNITY' ? 'world-badge-opportunity' : ''}`}>{KIND_LABEL[i.kind]}</span>{' '}
                  {i.title}
                </p>
                {i.detail ? <p className="world-row-meta">{i.detail}</p> : null}
                <p className="world-row-meta">
                  {i.probability !== null ? `Probability ${i.probability}` : 'No probability'}
                  {i.impact !== null ? ` · impact ${i.impact}` : ''}
                  {i.riskScore !== null ? ` · score ${i.riskScore.toFixed(2)}` : ''}
                </p>
              </div>
              {canEdit ? <Button variant="ghost" icon="trash" onClick={() => remove(i.id)} aria-label={`Remove ${i.title}`}>Remove</Button> : null}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
