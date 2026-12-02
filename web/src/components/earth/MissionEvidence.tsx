import { useCallback, useEffect, useState, type FormEvent } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import { EmptyState, ErrorState, LoadingState } from '../States';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { earthApi, type EvidenceDto, type Level } from '../../lib/earth/earthApi';
import { canContribute, canManage, hasErrors, validateEvidence, type Errors } from '../../lib/earth/rules';

export default function MissionEvidence({ missionId, level, userId }: { missionId: number; level: Level; userId: number }) {
  const [items, setItems] = useState<EvidenceDto[] | null>(null);
  const [error, setError] = useState('');
  const [label, setLabel] = useState('');
  const [url, setUrl] = useState('');
  const [note, setNote] = useState('');
  const [errors, setErrors] = useState<Errors<'label' | 'url' | 'note'>>({});

  const load = useCallback(async () => {
    setError('');
    try {
      setItems(await earthApi.evidence(missionId));
    } catch (e) {
      setError(getErrorMessage(e, 'Could not load evidence.'));
    }
  }, [missionId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function add(e: FormEvent) {
    e.preventDefault();
    const found = validateEvidence({ label, url, note });
    setErrors(found);
    if (hasErrors(found)) return;
    try {
      await earthApi.addEvidence(missionId, { label: label.trim(), url: url.trim() || undefined, note: note.trim() || undefined });
      setLabel(''); setUrl(''); setNote('');
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not add evidence.'));
    }
  }

  async function remove(id: number) {
    try {
      await earthApi.removeEvidence(missionId, id);
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not remove evidence.'));
    }
  }

  return (
    <div>
      <p className="field-hint">Evidence is what people attached. Its presence does not mean a figure has been verified.</p>
      {error ? <ErrorState message={error} onRetry={load} /> : null}
      {canContribute(level) ? (
        <form onSubmit={add} className="world-form" aria-label="Add evidence" noValidate>
          {errors.note && !errors.label && !errors.url ? <Banner text={errors.note} /> : null}
          <TextField label="Name" value={label} onChange={e => setLabel(e.target.value)} error={errors.label} maxLength={160} />
          <TextField label="Link (https only, optional)" value={url} onChange={e => setUrl(e.target.value)} error={errors.url} maxLength={500} />
          <TextField label="Note (optional if there is a link)" multiline rows={2} value={note} onChange={e => setNote(e.target.value)} maxLength={2000} />
          <Button type="submit">Add evidence</Button>
        </form>
      ) : <p className="field-hint">Join this mission to add evidence.</p>}
      {!error && items === null ? <LoadingState message="Loading evidence…" /> : null}
      {items && items.length === 0 ? <EmptyState icon="image" title="No evidence yet" message="Nothing has been attached to this mission." /> : null}
      <ul className="life-list" aria-label="Evidence">
        {items?.map(e => (
          <li key={e.id}>
            <strong>{e.label}</strong> · added by @{e.submittedByUsername}
            {e.url ? <> · <a href={e.url} target="_blank" rel="noopener noreferrer">open link</a></> : null}
            {e.note ? <p>{e.note}</p> : null}
            {e.submittedBy === userId || canManage(level) ? <Button variant="ghost" onClick={() => void remove(e.id)}>Remove</Button> : null}
          </li>
        ))}
      </ul>
    </div>
  );
}
