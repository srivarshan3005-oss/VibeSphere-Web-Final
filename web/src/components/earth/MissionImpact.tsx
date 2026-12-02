import { useCallback, useEffect, useState, type FormEvent } from 'react';
import Button from '../Button';
import { EmptyState, ErrorState, LoadingState } from '../States';
import TextField from '../TextField';
import { getErrorMessage } from '../../lib/api';
import { earthApi, type EvidenceDto, type ImpactDto, type ImpactStatus, type Level, type ReviewDto } from '../../lib/earth/earthApi';
import { canContribute, canVerify, groupByStatus, hasErrors, IMPACT_LABEL, validateImpact, type Errors } from '../../lib/earth/rules';

const ORDER: ImpactStatus[] = ['VERIFIED', 'ESTIMATED', 'REPORTED'];

export default function MissionImpact({ missionId, level, userId }: { missionId: number; level: Level; userId: number }) {
  const [items, setItems] = useState<ImpactDto[] | null>(null);
  const [evidence, setEvidence] = useState<EvidenceDto[]>([]);
  const [error, setError] = useState('');
  const [category, setCategory] = useState('');
  const [value, setValue] = useState('');
  const [unit, setUnit] = useState('');
  const [method, setMethod] = useState('');
  const [explanation, setExplanation] = useState('');
  const [estimated, setEstimated] = useState(false);
  const [picked, setPicked] = useState<number[]>([]);
  const [errors, setErrors] = useState<Errors<'category' | 'value' | 'unit' | 'explanation' | 'method'>>({});
  const [history, setHistory] = useState<{ id: number; rows: ReviewDto[] } | null>(null);

  const load = useCallback(async () => {
    setError('');
    try {
      const [i, e] = await Promise.all([earthApi.impacts(missionId), earthApi.evidence(missionId)]);
      setItems(i);
      setEvidence(e);
    } catch (err) {
      setError(getErrorMessage(err, 'Could not load impact figures.'));
    }
  }, [missionId]);

  useEffect(() => {
    void load();
  }, [load]);

  async function report(e: FormEvent) {
    e.preventDefault();
    const found = validateImpact({ category, value, unit, explanation, estimated, method });
    setErrors(found);
    if (hasErrors(found)) return;
    try {
      await earthApi.reportImpact(missionId, { category: category.trim(), value: Number(value), unit: unit.trim(), method: method.trim() || undefined, explanation: explanation.trim(), estimated, evidenceIds: picked });
      setCategory(''); setValue(''); setUnit(''); setMethod(''); setExplanation(''); setEstimated(false); setPicked([]);
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not report the figure.'));
    }
  }

  async function decide(i: ImpactDto, decision: 'VERIFIED' | 'REJECTED' | 'CORRECTION_REQUESTED') {
    const note = decision === 'VERIFIED' ? 'Checked against the attached evidence.' : decision === 'REJECTED' ? 'Not supported by the evidence.' : 'Please correct or add evidence.';
    try {
      await earthApi.review(missionId, i.id, decision, note, i.method ?? undefined);
      await load();
    } catch (err) {
      setError(getErrorMessage(err, 'Could not record the review.'));
    }
  }

  async function showHistory(id: number) {
    try {
      setHistory({ id, rows: await earthApi.reviews(missionId, id) });
    } catch (err) {
      setError(getErrorMessage(err, 'Could not load the review history.'));
    }
  }

  const groups = groupByStatus(items ?? []);

  return (
    <div>
      <p className="earth-note" role="note">Figures are grouped by how far they have been checked. A figure is Verified only after a mission reviewer, who did not report it, accepted it with evidence attached.</p>
      {error ? <ErrorState message={error} onRetry={load} /> : null}

      {canContribute(level) ? (
        <form onSubmit={report} className="world-form" aria-label="Report an impact figure" noValidate>
          <TextField label="What was measured" value={category} onChange={e => setCategory(e.target.value)} error={errors.category} maxLength={60} />
          <TextField label="Value" inputMode="decimal" value={value} onChange={e => setValue(e.target.value)} error={errors.value} />
          <TextField label="Unit" value={unit} onChange={e => setUnit(e.target.value)} error={errors.unit} maxLength={30} />
          <TextField label="How was it obtained?" multiline rows={2} value={explanation} onChange={e => setExplanation(e.target.value)} error={errors.explanation} maxLength={1000} />
          <label><input type="checkbox" checked={estimated} onChange={e => setEstimated(e.target.checked)} /> This is an estimate (not a measurement)</label>
          <TextField label={estimated ? 'Method (required for estimates)' : 'Method (optional)'} value={method} onChange={e => setMethod(e.target.value)} error={errors.method} maxLength={1000} />
          {evidence.length > 0 ? (
            <fieldset>
              <legend>Attach evidence</legend>
              {evidence.map(ev => (
                <label key={ev.id} style={{ display: 'block' }}>
                  <input type="checkbox" checked={picked.includes(ev.id)} onChange={() => setPicked(p => (p.includes(ev.id) ? p.filter(x => x !== ev.id) : [...p, ev.id]))} /> {ev.label}
                </label>
              ))}
            </fieldset>
          ) : <p className="field-hint">Add evidence first if you want to attach it to a figure.</p>}
          <Button type="submit">Report figure</Button>
        </form>
      ) : <p className="field-hint">Join this mission to report impact figures.</p>}

      {!error && items === null ? <LoadingState message="Loading impact figures…" /> : null}
      {items && items.length === 0 ? <EmptyState icon="image" title="No impact figures" message="Nothing has been reported yet." /> : null}

      {ORDER.map(status => groups[status].length === 0 ? null : (
        <section key={status} aria-label={`${IMPACT_LABEL[status]} figures`}>
          <h2><span className={`earth-status earth-status-${status}`}>{IMPACT_LABEL[status]}</span></h2>
          {groups[status].map(i => (
            <article key={i.id} className="earth-figure" aria-label={`${i.category} ${i.value} ${i.unit}`}>
              <strong>{i.category}: {i.value} {i.unit}</strong>
              <span>{i.explanation}</span>
              <span className="field-hint">
                Reported by @{i.reportedByUsername}{i.method ? ` · method: ${i.method}` : ''} · {i.evidenceIds.length} evidence item{i.evidenceIds.length === 1 ? '' : 's'}
                {i.status === 'VERIFIED' && i.verifiedAt ? ` · verified ${new Date(i.verifiedAt).toLocaleDateString()}` : ''}
              </span>
              <div className="earth-actions">
                {canVerify(level, userId, i) ? <Button variant="secondary" onClick={() => void decide(i, 'VERIFIED')}>Verify</Button> : null}
                {level === 'REVIEWER' && i.reportedBy !== userId ? <Button variant="ghost" onClick={() => void decide(i, 'CORRECTION_REQUESTED')}>Request correction</Button> : null}
                {level === 'REVIEWER' && i.reportedBy !== userId ? <Button variant="ghost" onClick={() => void decide(i, 'REJECTED')}>Reject</Button> : null}
                <Button variant="ghost" onClick={() => void showHistory(i.id)}>Review history</Button>
              </div>
              {history && history.id === i.id ? (
                history.rows.length === 0 ? <p className="field-hint">No reviews yet.</p> : (
                  <ul className="life-list" aria-label="Review history">
                    {history.rows.map(r => <li key={r.id}>{r.decision.replace('_', ' ').toLowerCase()} by @{r.reviewerUsername}: {r.note}</li>)}
                  </ul>
                )
              ) : null}
            </article>
          ))}
        </section>
      ))}
    </div>
  );
}
