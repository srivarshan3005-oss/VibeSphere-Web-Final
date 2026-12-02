import { useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import TextField from '../TextField';
import { EmptyState } from '../States';
import { getErrorMessage } from '../../lib/api';
import { hasErrors, validateEvidence, type Errors } from '../../lib/worlds/validation';
import { worldsApi, type EvidenceDto, type ItemDto, type ScenarioDto } from '../../lib/worlds/worldsApi';

type Props = {
  worldId: number;
  evidence: EvidenceDto[];
  items: ItemDto[];
  scenarios: ScenarioDto[];
  canEdit: boolean;
  onChanged: () => void;
};

/** Sources and evidence. Each one is attached to the world, or to one item or scenario. Links must be http(s). */
export default function WorldEvidence({ worldId, evidence, items, scenarios, canEdit, onChanged }: Props) {
  const [label, setLabel] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [note, setNote] = useState('');
  const [target, setTarget] = useState('world');
  const [errors, setErrors] = useState<Errors<'label' | 'sourceUrl' | 'note'>>({});
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  async function add(e: FormEvent) {
    e.preventDefault();
    const found = validateEvidence({ label, sourceUrl, note });
    setErrors(found);
    if (hasErrors(found)) return;
    setBusy(true);
    setMessage(null);
    const [kind, id] = target.split(':');
    try {
      await worldsApi.addEvidence(worldId, {
        label: label.trim(),
        sourceUrl: sourceUrl.trim() || undefined,
        note: note.trim() || undefined,
        itemId: kind === 'item' ? Number(id) : null,
        scenarioId: kind === 'scenario' ? Number(id) : null,
      });
      setLabel(''); setSourceUrl(''); setNote('');
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not save that evidence.') });
    } finally {
      setBusy(false);
    }
  }

  async function remove(id: number) {
    try {
      await worldsApi.removeEvidence(worldId, id);
      onChanged();
    } catch (err) {
      setMessage({ tone: 'error', text: getErrorMessage(err, 'Could not remove that evidence.') });
    }
  }

  const attachedName = (e: EvidenceDto) => {
    if (e.itemId) return `Item: ${items.find(i => i.id === e.itemId)?.title ?? '#' + e.itemId}`;
    if (e.scenarioId) return `Scenario: ${scenarios.find(s => s.id === e.scenarioId)?.name ?? '#' + e.scenarioId}`;
    return 'Whole world';
  };

  return (
    <div className="world-section">
      {message ? <Banner text={message.text} tone={message.tone} /> : null}

      {canEdit ? (
        <form onSubmit={add} noValidate className="world-form" aria-label="Add evidence">
          <TextField label="Source or evidence name" value={label} onChange={e => setLabel(e.target.value)} error={errors.label} maxLength={200} />
          <TextField label="Link (optional, http or https)" type="url" value={sourceUrl} onChange={e => setSourceUrl(e.target.value)} error={errors.sourceUrl} />
          <TextField label="Note (optional)" multiline rows={2} value={note} onChange={e => setNote(e.target.value)} error={errors.note} maxLength={2000} />
          <label className="field-label" htmlFor="evidence-target">Attach to</label>
          <select id="evidence-target" className="input" value={target} onChange={e => setTarget(e.target.value)}>
            <option value="world">Whole world</option>
            {items.map(i => <option key={`item:${i.id}`} value={`item:${i.id}`}>Item: {i.title}</option>)}
            {scenarios.map(s => <option key={`scenario:${s.id}`} value={`scenario:${s.id}`}>Scenario: {s.name}</option>)}
          </select>
          <div><Button type="submit" icon="plus" loading={busy}>Attach evidence</Button></div>
        </form>
      ) : null}

      {evidence.length === 0 ? <EmptyState title="No evidence yet" message="Attach sources so each assumption can be traced back to where it came from." /> : (
        <ul className="world-list" aria-label="Evidence" style={{ gridTemplateColumns: '1fr' }}>
          {evidence.map(e => (
            <li key={e.id} className="world-row">
              <div className="world-row-text">
                <p className="world-row-title">
                  {e.sourceUrl ? <a href={e.sourceUrl} target="_blank" rel="noopener noreferrer">{e.label}</a> : e.label}
                </p>
                <p className="world-row-meta">{attachedName(e)}</p>
                {e.note ? <p className="world-row-meta">{e.note}</p> : null}
              </div>
              {canEdit ? <Button variant="ghost" icon="trash" onClick={() => remove(e.id)} aria-label={`Remove evidence ${e.label}`}>Remove</Button> : null}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
