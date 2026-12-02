import { describe, expect, it } from 'vitest';
import { buildScenarioTree, flattenTree } from './scenarioTree';

const row = (id: number, name: string, parentId: number | null) => ({ id, name, parentId });

describe('buildScenarioTree', () => {
  it('nests branches under their parent with correct depth', () => {
    const roots = buildScenarioTree([row(1, 'Base', null), row(2, 'Fast', 1), row(3, 'Faster', 2)]);
    expect(roots).toHaveLength(1);
    const flat = flattenTree(roots);
    expect(flat.map(n => [n.name, n.depth])).toEqual([['Base', 0], ['Fast', 1], ['Faster', 2]]);
  });

  it('keeps siblings in alphabetical order', () => {
    const roots = buildScenarioTree([row(1, 'Base', null), row(2, 'Zeta', 1), row(3, 'Alpha', 1)]);
    expect(roots[0].children.map(c => c.name)).toEqual(['Alpha', 'Zeta']);
  });

  it('shows a scenario whose parent is missing as a root instead of dropping it', () => {
    const roots = buildScenarioTree([row(5, 'Orphan', 99)]);
    expect(roots.map(r => r.name)).toEqual(['Orphan']);
  });

  it('surfaces a parent cycle instead of losing those scenarios', () => {
    const flat = flattenTree(buildScenarioTree([row(1, 'A', 2), row(2, 'B', 1)]));
    expect(flat.map(n => n.name).sort()).toEqual(['A', 'B']);
  });

  it('treats a scenario that is its own parent as a root', () => {
    const roots = buildScenarioTree([row(1, 'Self', 1)]);
    expect(roots.map(r => r.name)).toEqual(['Self']);
  });

  it('returns an empty tree for no scenarios', () => {
    expect(buildScenarioTree([])).toEqual([]);
  });
});
