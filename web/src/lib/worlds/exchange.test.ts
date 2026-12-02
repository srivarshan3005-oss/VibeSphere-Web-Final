import { describe, expect, it } from 'vitest';
import { EXCHANGE_FORMAT, buildExport, parseImport } from './exchange';

const source = {
  title: 'Coastal cities',
  description: 'Flooding and housing',
  scenarios: [
    { id: 10, name: 'Base', description: null, parentId: null, modelJson: '{"variables":[],"dependencies":[],"outcome":[],"overrides":{}}' },
    { id: 11, name: 'Branch', description: 'Sea wall built', parentId: 10, modelJson: '{"variables":[],"dependencies":[],"outcome":[],"overrides":{}}' },
  ],
  items: [{ id: 20, kind: 'RISK' as const, title: 'Storm surge', detail: null, probability: 0.3, impact: 4 }],
  evidence: [{ label: 'Survey 2025', sourceUrl: 'https://example.org/s', note: null, itemId: 20, scenarioId: null }],
};

describe('buildExport', () => {
  it('writes a versioned, self-describing document', () => {
    const doc = buildExport(source, new Date('2026-01-01T00:00:00Z'));
    expect(doc.format).toBe(EXCHANGE_FORMAT);
    expect(doc.formatVersion).toBe(1);
    expect(doc.exportedAt).toBe('2026-01-01T00:00:00.000Z');
  });

  it('uses positional references, never database ids or user information', () => {
    const json = JSON.stringify(buildExport(source));
    expect(json).not.toMatch(/"id"|"ownerId"|"userId"|"createdBy"|"members"/);
    const doc = buildExport(source);
    expect(doc.scenarios[1].parentIndex).toBe(0);
    expect(doc.evidence[0].target).toEqual({ item: 0 });
  });

  it('round-trips through the importer without losing content', () => {
    const result = parseImport(JSON.stringify(buildExport(source)));
    expect(result.ok).toBe(true);
    if (!result.ok) return;
    expect(result.world.title).toBe('Coastal cities');
    expect(result.world.visibility).toBe('PRIVATE');
    expect(result.scenarios.map(s => s.name)).toEqual(['Base', 'Branch']);
    expect(result.scenarios[1].parentIndex).toBe(0);
    expect(result.items[0]).toMatchObject({ kind: 'RISK', title: 'Storm surge', probability: 0.3, impact: 4 });
    expect(result.evidence[0].target).toEqual({ item: 0 });
  });
});

describe('parseImport safety and validation', () => {
  it('rejects text that is not JSON', () => {
    const r = parseImport('{not json');
    expect(r.ok).toBe(false);
  });

  it('rejects a file that is not a VibeSphere export', () => {
    const r = parseImport(JSON.stringify({ format: 'something-else', formatVersion: 1, world: { title: 'x' } }));
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.errors.join(' ')).toMatch(/not a VibeSphere world export/);
  });

  it('rejects an unsupported format version', () => {
    const r = parseImport(JSON.stringify({ format: EXCHANGE_FORMAT, formatVersion: 99, world: { title: 'x' } }));
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.errors.join(' ')).toMatch(/Unsupported format version/);
  });

  it('ignores any owner, visibility or member fields smuggled into the file', () => {
    const doc = { ...buildExport(source), ownerId: 1, members: [{ userId: 2, role: 'EDITOR' }], world: { title: 'x', description: null, visibility: 'PUBLIC', ownerId: 5 } };
    const r = parseImport(JSON.stringify(doc));
    expect(r.ok).toBe(true);
    if (r.ok) expect(r.world.visibility).toBe('PRIVATE');
  });

  it('reports every problem, not only the first', () => {
    const doc = { format: EXCHANGE_FORMAT, formatVersion: 1, world: { title: '' }, items: [{ kind: 'FACT', title: '' }], scenarios: [{ name: '' }] };
    const r = parseImport(JSON.stringify(doc));
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.errors.length).toBeGreaterThanOrEqual(3);
  });

  it('rejects an evidence link to an item that is not in the file', () => {
    const doc = { ...buildExport(source), evidence: [{ label: 'x', target: { item: 9 } }] };
    const r = parseImport(JSON.stringify(doc));
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.errors.join(' ')).toMatch(/item that is not in the file/);
  });

  it('rejects a scenario whose parent appears later in the file (no forward references)', () => {
    const doc = { ...buildExport(source), scenarios: [{ name: 'A', parentIndex: 1, model: {} }, { name: 'B', parentIndex: null, model: {} }] };
    const r = parseImport(JSON.stringify(doc));
    expect(r.ok).toBe(false);
  });

  it('rejects a non-http evidence link', () => {
    const doc = { ...buildExport(source), evidence: [{ label: 'x', sourceUrl: 'javascript:alert(1)', target: 'world' }] };
    const r = parseImport(JSON.stringify(doc));
    expect(r.ok).toBe(false);
  });

  it('refuses files over the size limit before parsing them', () => {
    const r = parseImport('x'.repeat(2_000_001));
    expect(r.ok).toBe(false);
    if (!r.ok) expect(r.errors.join(' ')).toMatch(/too large/);
  });
});
