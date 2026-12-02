import type { GoalCategory, GoalDto, TimelineEvent } from './lifeApi';

export type Errors<T extends string> = Partial<Record<T, string>>;

export const CATEGORY_LABEL: Record<GoalCategory, string> = {
  CAREER: 'Career',
  HEALTH: 'Health',
  LEARNING: 'Learning',
  FINANCE: 'Finance',
  RELATIONSHIPS: 'Relationships',
  CREATIVE: 'Creative',
  OTHER: 'Other',
};

export function validateJourney(v: { title: string; description: string }): Errors<'title' | 'description'> {
  const e: Errors<'title' | 'description'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Give the journey a title.';
  else if (title.length > 160) e.title = 'Title must be 160 characters or fewer.';
  if (v.description.length > 4000) e.description = 'Description must be 4000 characters or fewer.';
  return e;
}

export function validateGoal(v: { title: string; targetDate: string }): Errors<'title' | 'targetDate'> {
  const e: Errors<'title' | 'targetDate'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Describe the goal.';
  else if (title.length > 160) e.title = 'Keep it to 160 characters.';
  if (v.targetDate && !/^\d{4}-\d{2}-\d{2}$/.test(v.targetDate)) e.targetDate = 'Use a valid date.';
  return e;
}

/** Attachment rule mirrors the backend: an uploaded file path or an https link, no whitespace. */
export function isSafeAttachment(url: string): boolean {
  if (!url.trim()) return true;
  if (url.length > 2048 || /\s/.test(url)) return false;
  return url.startsWith('/uploads/') || url.startsWith('https://');
}

export function validateReflection(v: { body: string; attachmentUrl: string }): Errors<'body' | 'attachmentUrl'> {
  const e: Errors<'body' | 'attachmentUrl'> = {};
  if (!v.body.trim()) e.body = 'Write something first.';
  else if (v.body.length > 8000) e.body = 'Keep it to 8000 characters.';
  if (!isSafeAttachment(v.attachmentUrl)) e.attachmentUrl = 'Use an uploaded file path or an https link.';
  return e;
}

export function hasErrors(e: Record<string, unknown>): boolean {
  return Object.keys(e).length > 0;
}

/** Groups goals by category, keeping the fixed category order and skipping empty categories. */
export function groupGoals(goals: GoalDto[]): { category: GoalCategory; goals: GoalDto[] }[] {
  return (Object.keys(CATEGORY_LABEL) as GoalCategory[])
    .map(category => ({ category, goals: goals.filter(g => g.category === category) }))
    .filter(g => g.goals.length > 0);
}

/** Groups timeline events by "YYYY-MM" in ascending order. */
export function groupTimelineByMonth(events: TimelineEvent[]): { month: string; events: TimelineEvent[] }[] {
  const map = new Map<string, TimelineEvent[]>();
  for (const e of [...events].sort((a, b) => a.date.localeCompare(b.date))) {
    const key = e.date.slice(0, 7);
    map.set(key, [...(map.get(key) ?? []), e]);
  }
  return [...map.entries()].map(([month, evs]) => ({ month, events: evs }));
}

export function clampProgress(n: number): number {
  if (!Number.isFinite(n)) return 0;
  return Math.max(0, Math.min(100, Math.round(n)));
}
