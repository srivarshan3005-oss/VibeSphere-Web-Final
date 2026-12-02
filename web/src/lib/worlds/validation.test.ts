import { describe, expect, it } from 'vitest';
import { hasErrors, validateEvidence, validateItem, validateWorld } from './validation';

describe('validateWorld', () => {
  it('requires a title and a known visibility', () => {
    expect(validateWorld({ title: '   ', description: '', visibility: 'PRIVATE' }).title).toMatch(/title/i);
    expect(validateWorld({ title: 'Ok', description: '', visibility: 'GLOBAL' }).visibility).toBeDefined();
  });

  it('accepts a valid world', () => {
    expect(hasErrors(validateWorld({ title: 'Coastal cities', description: '', visibility: 'SHARED' }))).toBe(false);
  });

  it('rejects a title over 160 characters', () => {
    expect(validateWorld({ title: 'x'.repeat(161), description: '', visibility: 'PRIVATE' }).title).toMatch(/160/);
  });
});

describe('validateItem', () => {
  const base = { kind: 'RISK', title: 'Flooding', detail: '', probability: '', impact: '' };

  it('accepts an item with no probability or impact', () => {
    expect(hasErrors(validateItem(base))).toBe(false);
  });

  it('requires probability between 0 and 1', () => {
    expect(validateItem({ ...base, probability: '1.5' }).probability).toBeDefined();
    expect(validateItem({ ...base, probability: '-0.1' }).probability).toBeDefined();
    expect(hasErrors(validateItem({ ...base, probability: '0.25' }))).toBe(false);
  });

  it('requires impact as a whole number from 1 to 5', () => {
    expect(validateItem({ ...base, impact: '6' }).impact).toBeDefined();
    expect(validateItem({ ...base, impact: '2.5' }).impact).toBeDefined();
    expect(hasErrors(validateItem({ ...base, impact: '4' }))).toBe(false);
  });

  it('rejects an unknown kind', () => {
    expect(validateItem({ ...base, kind: 'FACT' }).kind).toBeDefined();
  });
});

describe('validateEvidence', () => {
  it('requires a label', () => {
    expect(validateEvidence({ label: '', sourceUrl: '', note: '' }).label).toBeDefined();
  });

  it('allows an empty URL but rejects non-http links', () => {
    expect(hasErrors(validateEvidence({ label: 'Report', sourceUrl: '', note: '' }))).toBe(false);
    expect(validateEvidence({ label: 'x', sourceUrl: 'javascript:alert(1)', note: '' }).sourceUrl).toBeDefined();
    expect(validateEvidence({ label: 'x', sourceUrl: 'ftp://a', note: '' }).sourceUrl).toBeDefined();
  });
});
