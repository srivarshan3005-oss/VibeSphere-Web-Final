import { describe, expect, it } from 'vitest';
import type { GoalDto, TimelineEvent } from './lifeApi';
import { clampProgress, groupGoals, groupTimelineByMonth, hasErrors, isSafeAttachment, validateGoal, validateJourney, validateReflection } from './rules';

const goal = (over: Partial<GoalDto>): GoalDto => ({ id: 1, branchId: null, category: 'OTHER', title: 'g', description: null, status: 'OPEN', progress: 0, targetDate: null, ...over });

describe('life validation', () => {
  it('requires a journey title and limits lengths', () => {
    expect(validateJourney({ title: '  ', description: '' }).title).toBeTruthy();
    expect(validateJourney({ title: 'x'.repeat(161), description: '' }).title).toBeTruthy();
    expect(validateJourney({ title: 'ok', description: 'y'.repeat(4001) }).description).toBeTruthy();
    expect(hasErrors(validateJourney({ title: 'My path', description: '' }))).toBe(false);
  });
  it('validates goals and dates', () => {
    expect(validateGoal({ title: '', targetDate: '' }).title).toBeTruthy();
    expect(validateGoal({ title: 'Run', targetDate: '12/01/2026' }).targetDate).toBeTruthy();
    expect(hasErrors(validateGoal({ title: 'Run', targetDate: '2026-12-01' }))).toBe(false);
  });
  it('accepts only safe attachments, matching the backend rule', () => {
    expect(isSafeAttachment('')).toBe(true);
    expect(isSafeAttachment('/uploads/a.png')).toBe(true);
    expect(isSafeAttachment('https://example.org/x')).toBe(true);
    expect(isSafeAttachment('javascript:alert(1)')).toBe(false);
    expect(isSafeAttachment('http://example.org/x')).toBe(false);
    expect(isSafeAttachment('https://example.org/a b')).toBe(false);
    expect(validateReflection({ body: 'hi', attachmentUrl: 'data:text/html,x' }).attachmentUrl).toBeTruthy();
    expect(validateReflection({ body: ' ', attachmentUrl: '' }).body).toBeTruthy();
  });
});

describe('life helpers', () => {
  it('groups goals by category in fixed order and skips empty groups', () => {
    const groups = groupGoals([goal({ id: 1, category: 'HEALTH' }), goal({ id: 2, category: 'CAREER' }), goal({ id: 3, category: 'HEALTH' })]);
    expect(groups.map(g => g.category)).toEqual(['CAREER', 'HEALTH']);
    expect(groups[1].goals).toHaveLength(2);
  });
  it('groups timeline events by month, ascending', () => {
    const ev: TimelineEvent[] = [
      { type: 'DECISION', id: 1, title: 'b', date: '2026-12-05' },
      { type: 'MILESTONE', id: 2, title: 'a', date: '2026-11-30' },
      { type: 'GOAL_TARGET', id: 3, title: 'c', date: '2026-12-01' },
    ];
    const g = groupTimelineByMonth(ev);
    expect(g.map(x => x.month)).toEqual(['2026-11', '2026-12']);
    expect(g[1].events.map(e => e.id)).toEqual([3, 1]);
  });
  it('clamps progress', () => {
    expect(clampProgress(-3)).toBe(0);
    expect(clampProgress(140)).toBe(100);
    expect(clampProgress(33.4)).toBe(33);
    expect(clampProgress(Number.NaN)).toBe(0);
  });
});
