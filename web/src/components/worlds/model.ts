import type { ScenarioModel, Variable } from '../../lib/worlds/simulation';

/** Parse a stored scenario model. Throws a readable error for anything the simulation core would reject. */
export function parseModel(json: string): ScenarioModel {
  let raw: unknown;
  try {
    raw = JSON.parse(json);
  } catch {
    throw new Error('the scenario model is not valid JSON');
  }
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) throw new Error('the scenario model must be an object');
  const m = raw as Partial<ScenarioModel>;
  return {
    variables: Array.isArray(m.variables) ? m.variables : [],
    dependencies: Array.isArray(m.dependencies) ? m.dependencies : [],
    outcome: Array.isArray(m.outcome) ? m.outcome : [],
    overrides: m.overrides && typeof m.overrides === 'object' ? (m.overrides as Record<string, number>) : {},
  };
}

export function emptyModel(): ScenarioModel {
  return { variables: [], dependencies: [], outcome: [], overrides: {} };
}

export function newVariable(key: string): Variable {
  return { key, label: key, low: 0, base: 0, high: 0 };
}
