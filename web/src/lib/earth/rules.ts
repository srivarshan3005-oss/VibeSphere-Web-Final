import type { ImpactDto, ImpactStatus, Level, MissionStatus } from './earthApi';

export type Errors<T extends string> = Partial<Record<T, string>>;
export const hasErrors = (e: object) => Object.keys(e).length > 0;

export const STATUS_LABEL: Record<MissionStatus, string> = { DRAFT: 'Draft', ACTIVE: 'Active', PAUSED: 'Paused', COMPLETED: 'Completed', CANCELLED: 'Cancelled' };

/** Allowed next statuses. Mirrors the backend; the server is the authority and re-checks every change. */
export const NEXT_STATUS: Record<MissionStatus, MissionStatus[]> = {
  DRAFT: ['ACTIVE', 'CANCELLED'], ACTIVE: ['PAUSED', 'COMPLETED', 'CANCELLED'], PAUSED: ['ACTIVE', 'CANCELLED'], COMPLETED: [], CANCELLED: [],
};

/** Plain wording shown next to every impact figure. Reported is never presented as verified. */
export const IMPACT_LABEL: Record<ImpactStatus, string> = {
  REPORTED: 'Reported (not independently verified)', ESTIMATED: 'Estimate (not measured)', VERIFIED: 'Verified by a reviewer',
};

export const canContribute = (l: Level) => l === 'MEMBER' || l === 'REVIEWER' || l === 'COORDINATOR' || l === 'OWNER';
export const canManage = (l: Level) => l === 'COORDINATOR' || l === 'OWNER';
export const canReview = (l: Level) => l === 'REVIEWER';

export function validateMission(v: { title: string; summary: string; topic: string; regionText: string }): Errors<'title' | 'summary' | 'topic' | 'regionText'> {
  const e: Errors<'title' | 'summary' | 'topic' | 'regionText'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Give the mission a title.';
  else if (title.length > 160) e.title = 'Title must be 160 characters or fewer.';
  if (v.summary.length > 4000) e.summary = 'Summary must be 4000 characters or fewer.';
  if (v.topic.length > 60) e.topic = 'Topic must be 60 characters or fewer.';
  if (v.regionText.length > 120) e.regionText = 'Region must be 120 characters or fewer.';
  return e;
}

/** Evidence links must be https. Mirrors the backend and database rule. */
export function isValidEvidenceUrl(url: string): boolean {
  if (!url.trim()) return true;
  return url.length <= 500 && url.startsWith('https://') && url.length > 'https://'.length && !/\s/.test(url);
}

export function validateEvidence(v: { label: string; url: string; note: string }): Errors<'label' | 'url' | 'note'> {
  const e: Errors<'label' | 'url' | 'note'> = {};
  if (!v.label.trim()) e.label = 'Name the evidence.';
  else if (v.label.length > 160) e.label = 'Keep the name to 160 characters.';
  if (!isValidEvidenceUrl(v.url)) e.url = 'A link must start with https://';
  if (!v.url.trim() && !v.note.trim()) e.note = 'Add a link or a note describing the evidence.';
  if (v.note.length > 2000) e.note = 'Keep the note to 2000 characters.';
  return e;
}

export function validateImpact(v: { category: string; value: string; unit: string; explanation: string; estimated: boolean; method: string }): Errors<'category' | 'value' | 'unit' | 'explanation' | 'method'> {
  const e: Errors<'category' | 'value' | 'unit' | 'explanation' | 'method'> = {};
  if (!v.category.trim()) e.category = 'What is being measured?';
  const n = Number(v.value);
  if (!v.value.trim() || Number.isNaN(n)) e.value = 'Enter a number.';
  else if (n < 0) e.value = 'The value cannot be negative.';
  if (!v.unit.trim()) e.unit = 'Enter the unit.';
  if (!v.explanation.trim()) e.explanation = 'Explain how this figure was obtained.';
  if (v.estimated && !v.method.trim()) e.method = 'An estimate must state its method.';
  return e;
}

/** Group impact figures by status so reported, estimated and verified are never mixed into one list. */
export function groupByStatus(impacts: ImpactDto[]): Record<ImpactStatus, ImpactDto[]> {
  const out: Record<ImpactStatus, ImpactDto[]> = { VERIFIED: [], ESTIMATED: [], REPORTED: [] };
  for (const i of impacts) out[i.status].push(i);
  return out;
}

/** Whether the viewer could verify this figure: a reviewer who did not report it, with evidence attached. */
export function canVerify(level: Level, userId: number, i: ImpactDto): boolean {
  return canReview(level) && i.reportedBy !== userId && i.status !== 'VERIFIED' && i.evidenceIds.length > 0;
}
