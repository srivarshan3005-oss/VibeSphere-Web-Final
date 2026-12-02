import { useState } from 'react';
import Banner from '../Banner';
import Button from '../Button';
import { getErrorMessage } from '../../lib/api';
import { buildExport, parseImport } from '../../lib/worlds/exchange';
import { worldsApi, type ScenarioDto, type ItemDto, type EvidenceDto, type WorldSummary } from '../../lib/worlds/worldsApi';

type Props = { world: WorldSummary; scenarios: ScenarioDto[]; items: ItemDto[]; evidence: EvidenceDto[] };

/** Export this world as JSON, or import a world export as a new world the signed-in user owns. */
export function WorldExport({ world, scenarios, items, evidence }: Props) {
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);

  function download() {
    const doc = buildExport({
      title: world.title,
      description: world.description,
      scenarios: scenarios.map(s => ({ id: s.id, name: s.name, description: s.description, parentId: s.parentId, modelJson: s.modelJson })),
      items: items.map(i => ({ id: i.id, kind: i.kind, title: i.title, detail: i.detail, probability: i.probability, impact: i.impact })),
      evidence: evidence.map(e => ({ label: e.label, sourceUrl: e.sourceUrl, note: e.note, itemId: e.itemId, scenarioId: e.scenarioId })),
    });
    const blob = new Blob([JSON.stringify(doc, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${world.title.replace(/[^a-z0-9]+/gi, '-').toLowerCase() || 'world'}.vibesphere-world.json`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    setMessage({ tone: 'info', text: 'Export downloaded. It contains the world content only, not members or history.' });
  }

  return (
    <section aria-labelledby="export-heading" className="simulation-result">
      <h2 id="export-heading" className="world-card-title">Export</h2>
      {message ? <Banner text={message.text} tone={message.tone} /> : null}
      <p className="simulation-note">Downloads the world, its scenarios, items and evidence as JSON.</p>
      <Button variant="secondary" icon="image" onClick={download}>Download world (JSON)</Button>
    </section>
  );
}

/** Import a world export. Shows every validation problem and creates nothing unless the whole file is valid. */
export function WorldImport({ onImported }: { onImported: (id: number) => void }) {
  const [errors, setErrors] = useState<string[]>([]);
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  async function onFile(file: File | undefined) {
    setErrors([]);
    setMessage(null);
    if (!file) return;
    const parsed = parseImport(await file.text());
    if (!parsed.ok) { setErrors(parsed.errors); return; }
    setBusy(true);
    try {
      const created = await worldsApi.create({ title: parsed.world.title, description: parsed.world.description ?? undefined, visibility: 'PRIVATE' });
      const scenarioIds: number[] = [];
      for (const s of parsed.scenarios) {
        const parentId = s.parentIndex !== null ? scenarioIds[s.parentIndex] ?? null : null;
        const row = await worldsApi.createScenario(created.id, { name: s.name, description: s.description ?? undefined, parentId, modelJson: s.modelJson });
        scenarioIds.push(row.id);
      }
      const itemIds: number[] = [];
      for (const it of parsed.items) {
        const row = await worldsApi.addItem(created.id, { kind: it.kind, title: it.title, detail: it.detail ?? undefined, probability: it.probability ?? undefined, impact: it.impact ?? undefined });
        itemIds.push(row.id);
      }
      for (const e of parsed.evidence) {
        const target = e.target;
        await worldsApi.addEvidence(created.id, {
          label: e.label,
          sourceUrl: e.sourceUrl ?? undefined,
          note: e.note ?? undefined,
          itemId: typeof target === 'object' && 'item' in target ? itemIds[target.item] : null,
          scenarioId: typeof target === 'object' && 'scenario' in target ? scenarioIds[target.scenario] : null,
        });
      }
      onImported(created.id);
    } catch (err) {
      setMessage({ tone: 'error', text: `Import stopped part way. The new world was created with what imported. ${getErrorMessage(err, '')}` });
    } finally {
      setBusy(false);
    }
  }

  return (
    <section aria-labelledby="import-heading" className="simulation-result">
      <h2 id="import-heading" className="world-card-title">Import a world</h2>
      <p className="simulation-note">Choose a file exported from VibeSphere. It becomes a new private world you own. Ownership and members in the file are ignored.</p>
      {message ? <Banner text={message.text} /> : null}
      {errors.length > 0 ? (
        <div className="banner banner-error" role="alert">
          <strong>This file cannot be imported. Fix these problems and try again:</strong>
          <ul>{errors.map(e => <li key={e}>{e}</li>)}</ul>
        </div>
      ) : null}
      <label className="field-label" htmlFor="import-file">World export file (.json)</label>
      <input id="import-file" type="file" accept="application/json,.json" disabled={busy}
        onChange={e => void onFile(e.target.files?.[0])} />
    </section>
  );
}
