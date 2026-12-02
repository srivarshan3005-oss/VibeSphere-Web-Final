import { describe, expect, it } from 'vitest';
import type { ImpactDto } from './earthApi';
import { canVerify, groupByStatus, isValidEvidenceUrl, NEXT_STATUS, IMPACT_LABEL, validateEvidence, validateImpact, validateMission } from './rules';

const impact = (over: Partial<ImpactDto> = {}): ImpactDto => ({ id: 1, category: 'trees', value: 10, unit: 'count', method: null, source: null, measuredOn: null, status: 'REPORTED', statusLabel: '', explanation: 'x', reportedBy: 2, reportedByUsername: 'a', verifiedBy: null, verifiedAt: null, evidenceIds: [5], createdAt: '', ...over });

describe('earth rules', () => {
  it('validates a mission title', () => {
    expect(validateMission({ title: ' ', summary: '', topic: '', regionText: '' }).title).toBeDefined();
    expect(validateMission({ title: 'x'.repeat(161), summary: '', topic: '', regionText: '' }).title).toBeDefined();
    expect(validateMission({ title: 'River clean-up', summary: '', topic: '', regionText: '' })).toEqual({});
  });
  it('accepts only https evidence links', () => {
    expect(isValidEvidenceUrl('')).toBe(true);
    expect(isValidEvidenceUrl('https://example.org/a')).toBe(true);
    expect(isValidEvidenceUrl('http://example.org')).toBe(false);
    expect(isValidEvidenceUrl('javascript:alert(1)')).toBe(false);
    expect(isValidEvidenceUrl('https://')).toBe(false);
    expect(isValidEvidenceUrl('https://a b')).toBe(false);
  });
  it('needs a link or a note for evidence', () => {
    expect(validateEvidence({ label: 'Photo', url: '', note: '' }).note).toBeDefined();
    expect(validateEvidence({ label: 'Photo', url: '', note: 'field notes' })).toEqual({});
    expect(validateEvidence({ label: '', url: 'https://example.org', note: '' }).label).toBeDefined();
  });
  it('validates impact reports and requires a method for estimates', () => {
    const ok = { category: 'trees', value: '120', unit: 'count', explanation: 'Counted', estimated: false, method: '' };
    expect(validateImpact(ok)).toEqual({});
    expect(validateImpact({ ...ok, value: '-1' }).value).toBeDefined();
    expect(validateImpact({ ...ok, value: 'abc' }).value).toBeDefined();
    expect(validateImpact({ ...ok, value: '' }).value).toBeDefined();
    expect(validateImpact({ ...ok, estimated: true }).method).toBeDefined();
    expect(validateImpact({ ...ok, estimated: true, method: 'Model X' })).toEqual({});
  });
  it('never labels reported figures as verified', () => {
    expect(IMPACT_LABEL.REPORTED).toContain('not independently verified');
    expect(IMPACT_LABEL.ESTIMATED).toContain('not measured');
    expect(IMPACT_LABEL.VERIFIED).toBe('Verified by a reviewer');
  });
  it('keeps statuses in separate groups', () => {
    const g = groupByStatus([impact({ id: 1 }), impact({ id: 2, status: 'VERIFIED' }), impact({ id: 3, status: 'ESTIMATED' }), impact({ id: 4 })]);
    expect(g.REPORTED.map(i => i.id)).toEqual([1, 4]);
    expect(g.VERIFIED.map(i => i.id)).toEqual([2]);
    expect(g.ESTIMATED.map(i => i.id)).toEqual([3]);
  });
  it('only offers verification to a different reviewer when evidence exists', () => {
    expect(canVerify('REVIEWER', 9, impact())).toBe(true);
    expect(canVerify('REVIEWER', 2, impact())).toBe(false);
    expect(canVerify('OWNER', 9, impact())).toBe(false);
    expect(canVerify('REVIEWER', 9, impact({ evidenceIds: [] }))).toBe(false);
    expect(canVerify('REVIEWER', 9, impact({ status: 'VERIFIED' }))).toBe(false);
  });
  it('final mission statuses have no next status', () => {
    expect(NEXT_STATUS.COMPLETED).toEqual([]);
    expect(NEXT_STATUS.CANCELLED).toEqual([]);
    expect(NEXT_STATUS.DRAFT).toContain('ACTIVE');
  });
});
