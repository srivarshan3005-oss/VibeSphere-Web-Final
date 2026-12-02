import type { ItemKind, Visibility } from './worldsApi';

export type Errors<T extends string> = Partial<Record<T, string>>;

const VISIBILITIES: Visibility[] = ['PRIVATE', 'SHARED', 'PUBLIC'];
const KINDS: ItemKind[] = ['ASSUMPTION', 'CONSTRAINT', 'RISK', 'UNCERTAINTY', 'OPPORTUNITY'];

export function validateWorld(v: { title: string; description: string; visibility: string }): Errors<'title' | 'description' | 'visibility'> {
  const e: Errors<'title' | 'description' | 'visibility'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Give the world a title.';
  else if (title.length > 160) e.title = 'Title must be 160 characters or fewer.';
  if (v.description.length > 4000) e.description = 'Description must be 4000 characters or fewer.';
  if (!VISIBILITIES.includes(v.visibility as Visibility)) e.visibility = 'Choose private, shared or public.';
  return e;
}

export function validateItem(v: { kind: string; title: string; detail: string; probability: string; impact: string }): Errors<'kind' | 'title' | 'detail' | 'probability' | 'impact'> {
  const e: Errors<'kind' | 'title' | 'detail' | 'probability' | 'impact'> = {};
  if (!KINDS.includes(v.kind as ItemKind)) e.kind = 'Choose a type.';
  const title = v.title.trim();
  if (!title) e.title = 'Describe the item.';
  else if (title.length > 200) e.title = 'Keep it to 200 characters.';
  if (v.detail.length > 2000) e.detail = 'Detail must be 2000 characters or fewer.';
  if (v.probability !== '') {
    const p = Number(v.probability);
    if (!Number.isFinite(p) || p < 0 || p > 1) e.probability = 'Probability must be between 0 and 1.';
  }
  if (v.impact !== '') {
    const i = Number(v.impact);
    if (!Number.isInteger(i) || i < 1 || i > 5) e.impact = 'Impact must be a whole number from 1 to 5.';
  }
  return e;
}

export function validateEvidence(v: { label: string; sourceUrl: string; note: string }): Errors<'label' | 'sourceUrl' | 'note'> {
  const e: Errors<'label' | 'sourceUrl' | 'note'> = {};
  const label = v.label.trim();
  if (!label) e.label = 'Name the source or evidence.';
  else if (label.length > 200) e.label = 'Keep the name to 200 characters.';
  if (v.sourceUrl.trim() && !/^https?:\/\/\S+$/i.test(v.sourceUrl.trim())) e.sourceUrl = 'Use a full http or https link.';
  if (v.note.length > 2000) e.note = 'Note must be 2000 characters or fewer.';
  return e;
}

export const hasErrors = (e: object) => Object.keys(e).length > 0;
