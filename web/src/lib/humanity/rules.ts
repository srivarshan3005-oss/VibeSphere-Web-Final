import type { EntryDto, EntryKind, SpaceAccess } from './hmApi';

export type Errors<T extends string> = Partial<Record<T, string>>;

export const KIND_LABEL: Record<EntryKind, string> = { IDEA: 'Idea', PROPOSAL: 'Proposal', CONTRIBUTION: 'Contribution', DISCUSSION: 'Discussion' };

export function validateSpace(v: { title: string; description: string; topic: string }): Errors<'title' | 'description' | 'topic'> {
  const e: Errors<'title' | 'description' | 'topic'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Give the space a title.';
  else if (title.length > 160) e.title = 'Title must be 160 characters or fewer.';
  if (v.description.length > 4000) e.description = 'Description must be 4000 characters or fewer.';
  if (v.topic.length > 60) e.topic = 'Topic must be 60 characters or fewer.';
  return e;
}

export function validateEntry(v: { title: string; body: string }): Errors<'title' | 'body'> {
  const e: Errors<'title' | 'body'> = {};
  const title = v.title.trim();
  if (!title) e.title = 'Give it a title.';
  else if (title.length > 200) e.title = 'Title must be 200 characters or fewer.';
  if (!v.body.trim()) e.body = 'Write the details.';
  else if (v.body.length > 8000) e.body = 'Keep it to 8000 characters.';
  return e;
}

/** Sources are human-entered references: an https link or no link. Mirrors the backend rule. */
export function isValidSourceUrl(url: string): boolean {
  if (!url.trim()) return true;
  return url.length <= 2048 && url.startsWith('https://') && !/\s/.test(url);
}

export function validateSource(v: { label: string; url: string }): Errors<'label' | 'url'> {
  const e: Errors<'label' | 'url'> = {};
  if (!v.label.trim()) e.label = 'Name the source.';
  else if (v.label.length > 200) e.label = 'Keep the name to 200 characters.';
  if (!isValidSourceUrl(v.url)) e.url = 'A source link must start with https://';
  return e;
}

export function hasErrors(e: Record<string, unknown>): boolean {
  return Object.keys(e).length > 0;
}

export const isModerator = (a: SpaceAccess) => a === 'MODERATOR' || a === 'OWNER';
export const isVotableKind = (k: EntryKind) => k === 'IDEA' || k === 'PROPOSAL';

/** Sorts a copy of the entries: newest first, or highest score first (ties: newest first). */
export function sortEntries(entries: EntryDto[], by: 'new' | 'top'): EntryDto[] {
  const copy = [...entries];
  copy.sort((a, b) => {
    if (by === 'top' && b.votes.score !== a.votes.score) return b.votes.score - a.votes.score;
    return b.createdAt.localeCompare(a.createdAt);
  });
  return copy;
}
