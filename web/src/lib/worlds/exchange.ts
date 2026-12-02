import { hasErrors, validateEvidence, validateItem, validateWorld } from './validation';
import type { ItemKind, Visibility } from './worldsApi';

/**
 * World export/import format, version 1. JSON only.
 * Export contains the world's content and nothing about users: no ids, owners, members, access or history.
 * Import validates every field, never trusts identifiers or permissions in the file, and never runs code.
 */
export const EXCHANGE_FORMAT = 'vibesphere.possibility-world';
export const EXCHANGE_VERSION = 1;

export type ExportedWorld = {
  format: typeof EXCHANGE_FORMAT;
  formatVersion: typeof EXCHANGE_VERSION;
  exportedAt: string;
  world: { title: string; description: string | null };
  scenarios: { name: string; description: string | null; parentIndex: number | null; model: unknown }[];
  items: { kind: ItemKind; title: string; detail: string | null; probability: number | null; impact: number | null }[];
  evidence: { label: string; sourceUrl: string | null; note: string | null; target: 'world' | { item: number } | { scenario: number } }[];
  notice: string;
};

type Source = {
  title: string;
  description: string | null;
  scenarios: { id: number; name: string; description: string | null; parentId: number | null; modelJson: string }[];
  items: { id: number; kind: ItemKind; title: string; detail: string | null; probability: number | null; impact: number | null }[];
  evidence: { label: string; sourceUrl: string | null; note: string | null; itemId: number | null; scenarioId: number | null }[];
};

export function buildExport(src: Source, now: Date = new Date()): ExportedWorld {
  const scenarioIndex = new Map(src.scenarios.map((s, i) => [s.id, i]));
  const itemIndex = new Map(src.items.map((it, i) => [it.id, i]));
  return {
    format: EXCHANGE_FORMAT,
    formatVersion: EXCHANGE_VERSION,
    exportedAt: now.toISOString(),
    world: { title: src.title, description: src.description },
    scenarios: src.scenarios.map(s => ({
      name: s.name,
      description: s.description,
      parentIndex: s.parentId !== null && scenarioIndex.has(s.parentId) ? scenarioIndex.get(s.parentId)! : null,
      model: safeJson(s.modelJson),
    })),
    items: src.items.map(it => ({ kind: it.kind, title: it.title, detail: it.detail, probability: it.probability, impact: it.impact })),
    evidence: src.evidence.map(e => ({
      label: e.label,
      sourceUrl: e.sourceUrl,
      note: e.note,
      target: e.itemId !== null && itemIndex.has(e.itemId) ? { item: itemIndex.get(e.itemId)! }
        : e.scenarioId !== null && scenarioIndex.has(e.scenarioId) ? { scenario: scenarioIndex.get(e.scenarioId)! }
        : 'world',
    })),
    notice: 'Exported content. Simulation outputs are not included and are recomputed from the models on import.',
  };
}

function safeJson(s: string): unknown {
  try { return JSON.parse(s); } catch { return {}; }
}

type ItemValue = { kind: ItemKind; title: string; detail: string | null; probability: number | null; impact: number | null };
type EvidenceValue = { label: string; sourceUrl: string | null; note: string | null; target: 'world' | { item: number } | { scenario: number } };

export type ImportResult =
  | { ok: true; world: { title: string; description: string | null; visibility: Visibility }; scenarios: { name: string; description: string | null; parentIndex: number | null; modelJson: string }[]; items: { kind: ItemKind; title: string; detail: string | null; probability: number | null; impact: number | null }[]; evidence: { label: string; sourceUrl: string | null; note: string | null; target: 'world' | { item: number } | { scenario: number } }[] }
  | { ok: false; errors: string[] };

const MAX_SCENARIOS = 100;
const MAX_ITEMS = 1000;
const MAX_EVIDENCE = 1000;
const MAX_FILE_CHARS = 2_000_000;

/** Parse and validate an export file. Returns every problem found, not just the first. */
export function parseImport(text: string): ImportResult {
  if (text.length > MAX_FILE_CHARS) return { ok: false, errors: ['The file is too large (over 2 MB).'] };
  let raw: unknown;
  try { raw = JSON.parse(text); } catch { return { ok: false, errors: ['The file is not valid JSON.'] }; }
  const errors: string[] = [];
  if (!isObj(raw)) return { ok: false, errors: ['The file must contain a JSON object.'] };
  if (raw.format !== EXCHANGE_FORMAT) errors.push(`This is not a VibeSphere world export (format must be "${EXCHANGE_FORMAT}").`);
  if (raw.formatVersion !== EXCHANGE_VERSION) errors.push(`Unsupported format version. This app reads version ${EXCHANGE_VERSION}.`);

  const w = isObj(raw.world) ? raw.world : {};
  const title = typeof w.title === 'string' ? w.title : '';
  const description = typeof w.description === 'string' ? w.description : null;
  const wv = validateWorld({ title, description: description ?? '', visibility: 'PRIVATE' });
  if (hasErrors(wv)) errors.push(`World: ${Object.values(wv).join(' ')}`);

  const scenarios = Array.isArray(raw.scenarios) ? raw.scenarios : [];
  if (scenarios.length > MAX_SCENARIOS) errors.push(`At most ${MAX_SCENARIOS} scenarios can be imported.`);
  const outScenarios: { name: string; description: string | null; parentIndex: number | null; modelJson: string }[] = [];
  scenarios.slice(0, MAX_SCENARIOS).forEach((s, i) => {
    if (!isObj(s) || typeof s.name !== 'string' || !s.name.trim() || s.name.length > 120) {
      errors.push(`Scenario ${i + 1}: needs a name of 1 to 120 characters.`);
      return;
    }
    const parentIndex = typeof s.parentIndex === 'number' && Number.isInteger(s.parentIndex) ? s.parentIndex : null;
    if (parentIndex !== null && (parentIndex < 0 || parentIndex >= i)) {
      errors.push(`Scenario ${i + 1}: parent must be an earlier scenario in the file.`);
    }
    if (!isObj(s.model)) { errors.push(`Scenario ${i + 1}: model must be an object.`); return; }
    outScenarios.push({ name: s.name.trim(), description: typeof s.description === 'string' ? s.description : null, parentIndex: parentIndex !== null && parentIndex >= 0 && parentIndex < i ? parentIndex : null, modelJson: JSON.stringify(s.model) });
  });

  const items = Array.isArray(raw.items) ? raw.items : [];
  if (items.length > MAX_ITEMS) errors.push(`At most ${MAX_ITEMS} items can be imported.`);
  const outItems: ItemValue[] = [];
  items.slice(0, MAX_ITEMS).forEach((it, i) => {
    const item = itemOf(it);
    if (!item.ok) { errors.push(`Item ${i + 1}: ${item.error}`); return; }
    outItems.push(item.value);
  });

  const evidence = Array.isArray(raw.evidence) ? raw.evidence : [];
  if (evidence.length > MAX_EVIDENCE) errors.push(`At most ${MAX_EVIDENCE} evidence entries can be imported.`);
  const outEvidence: EvidenceValue[] = [];
  evidence.slice(0, MAX_EVIDENCE).forEach((e, i) => {
    const ev = evidenceOf(e, outItems.length, outScenarios.length);
    if (!ev.ok) { errors.push(`Evidence ${i + 1}: ${ev.error}`); return; }
    outEvidence.push(ev.value);
  });

  if (errors.length > 0) return { ok: false, errors };
  return { ok: true, world: { title: title.trim(), description: description?.trim() || null, visibility: 'PRIVATE' }, scenarios: outScenarios, items: outItems, evidence: outEvidence };
}

function itemOf(it: unknown): { ok: true; value: ItemValue } | { ok: false; error: string } {
  if (!isObj(it)) return { ok: false, error: 'must be an object' };
  const v = validateItem({
    kind: String(it.kind ?? ''),
    title: typeof it.title === 'string' ? it.title : '',
    detail: typeof it.detail === 'string' ? it.detail : '',
    probability: it.probability === null || it.probability === undefined ? '' : String(it.probability),
    impact: it.impact === null || it.impact === undefined ? '' : String(it.impact),
  });
  if (hasErrors(v)) return { ok: false, error: Object.values(v).join(' ') };
  return { ok: true, value: {
    kind: it.kind as ItemKind,
    title: (it.title as string).trim(),
    detail: typeof it.detail === 'string' && it.detail.trim() ? it.detail.trim() : null,
    probability: it.probability === null || it.probability === undefined ? null : Number(it.probability),
    impact: it.impact === null || it.impact === undefined ? null : Number(it.impact),
  } };
}

function evidenceOf(e: unknown, itemCount: number, scenarioCount: number): { ok: true; value: EvidenceValue } | { ok: false; error: string } {
  if (!isObj(e)) return { ok: false, error: 'must be an object' };
  const v = validateEvidence({
    label: typeof e.label === 'string' ? e.label : '',
    sourceUrl: typeof e.sourceUrl === 'string' ? e.sourceUrl : '',
    note: typeof e.note === 'string' ? e.note : '',
  });
  if (hasErrors(v)) return { ok: false, error: Object.values(v).join(' ') };
  let target: 'world' | { item: number } | { scenario: number } = 'world';
  if (isObj(e.target)) {
    if (typeof e.target.item === 'number') {
      if (!Number.isInteger(e.target.item) || e.target.item < 0 || e.target.item >= itemCount) return { ok: false, error: 'points at an item that is not in the file' };
      target = { item: e.target.item };
    } else if (typeof e.target.scenario === 'number') {
      if (!Number.isInteger(e.target.scenario) || e.target.scenario < 0 || e.target.scenario >= scenarioCount) return { ok: false, error: 'points at a scenario that is not in the file' };
      target = { scenario: e.target.scenario };
    }
  }
  return { ok: true, value: {
    label: (e.label as string).trim(),
    sourceUrl: typeof e.sourceUrl === 'string' && e.sourceUrl.trim() ? e.sourceUrl.trim() : null,
    note: typeof e.note === 'string' && e.note.trim() ? e.note.trim() : null,
    target,
  } };
}

function isObj(v: unknown): v is Record<string, unknown> {
  return typeof v === 'object' && v !== null && !Array.isArray(v);
}
