import { buildScenarioTree, flattenTree } from '../../lib/worlds/scenarioTree';
import type { ScenarioDto } from '../../lib/worlds/worldsApi';

type Props = { scenarios: ScenarioDto[]; selected: number[]; onToggle: (id: number) => void };

/**
 * Visual branch tree of a world's scenarios. Rendered as a nested list (ARIA tree semantics would require
 * arrow-key tree navigation, which this view does not claim). Each row is a real checkbox, so the tree
 * is also the comparison picker.
 */
export default function ScenarioTreeView({ scenarios, selected, onToggle }: Props) {
  const roots = buildScenarioTree(scenarios);
  const rows = flattenTree(roots);
  if (rows.length === 0) return null;
  return (
    <ul className="scenario-tree" aria-label="Scenario branches">
      {rows.map(n => (
        <li key={n.id} className="scenario-tree-item" style={{ marginLeft: `${n.depth * 1.5}rem` }}>
          <label className="scenario-tree-label">
            <input type="checkbox" checked={selected.includes(n.id)} onChange={() => onToggle(n.id)} aria-label={`Compare ${n.name}`} />
            <span>{n.depth > 0 ? '↳ ' : ''}{n.name}</span>
          </label>
        </li>
      ))}
    </ul>
  );
}
