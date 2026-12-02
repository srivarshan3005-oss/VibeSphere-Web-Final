import { describe, expect, it } from 'vitest';
import type { EntryDto } from './hmApi';
import { hasErrors, isModerator, isValidSourceUrl, isVotableKind, sortEntries, validateEntry, validateSource, validateSpace } from './rules';

const entry = (over: Partial<EntryDto>): EntryDto => ({ id: 1, spaceId: 1, authorId: 2, kind: 'IDEA', title: 't', body: 'b', status: 'OPEN', hidden: false, aiGenerated: false, createdAt: '2026-01-01T00:00:00Z', votes: { score: 0, up: 0, down: 0, myVote: 0 }, sourceCount: 0, ...over });

describe('humanity validation', () => {
  it('requires a space title and limits lengths', () => {
    expect(validateSpace({ title: ' ', description: '', topic: '' }).title).toBeTruthy();
    expect(validateSpace({ title: 'x'.repeat(161), description: '', topic: '' }).title).toBeTruthy();
    expect(validateSpace({ title: 'ok', description: '', topic: 'y'.repeat(61) }).topic).toBeTruthy();
    expect(hasErrors(validateSpace({ title: 'Climate', description: '', topic: 'science' }))).toBe(false);
  });
  it('requires entry title and body', () => {
    expect(validateEntry({ title: '', body: 'x' }).title).toBeTruthy();
    expect(validateEntry({ title: 'x', body: '  ' }).body).toBeTruthy();
    expect(hasErrors(validateEntry({ title: 'x', body: 'y' }))).toBe(false);
  });
  it('accepts only https source links, matching the backend', () => {
    expect(isValidSourceUrl('')).toBe(true);
    expect(isValidSourceUrl('https://example.org/p')).toBe(true);
    expect(isValidSourceUrl('http://example.org')).toBe(false);
    expect(isValidSourceUrl('javascript:alert(1)')).toBe(false);
    expect(validateSource({ label: '', url: '' }).label).toBeTruthy();
    expect(validateSource({ label: 'Paper', url: 'ftp://x' }).url).toBeTruthy();
  });
});

describe('humanity helpers', () => {
  it('knows who moderates and what is votable', () => {
    expect(isModerator('OWNER')).toBe(true);
    expect(isModerator('MODERATOR')).toBe(true);
    expect(isModerator('MEMBER')).toBe(false);
    expect(isVotableKind('IDEA')).toBe(true);
    expect(isVotableKind('DISCUSSION')).toBe(false);
  });
  it('sorts by newest or by score without mutating the input', () => {
    const list = [entry({ id: 1, createdAt: '2026-01-01T00:00:00Z', votes: { score: 5, up: 5, down: 0, myVote: 0 } }), entry({ id: 2, createdAt: '2026-02-01T00:00:00Z' }), entry({ id: 3, createdAt: '2026-03-01T00:00:00Z' })];
    expect(sortEntries(list, 'new').map(e => e.id)).toEqual([3, 2, 1]);
    expect(sortEntries(list, 'top').map(e => e.id)).toEqual([1, 3, 2]);
    expect(list.map(e => e.id)).toEqual([1, 2, 3]);
  });
});
