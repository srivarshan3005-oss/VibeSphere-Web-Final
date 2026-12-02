/**
 * Possibility Worlds simulation core.
 *
 * Pure functions only: no network, no storage, no randomness without an explicit seed.
 * Every result is reproducible from the same inputs and is labelled as a SIMULATION,
 * never a prediction. Inputs, assumptions and limitations are returned with each result.
 *
 * Model: a scenario has numeric variables with a low/base/high range. Each variable can
 * depend on others through a linear weight. Outcomes are computed by evaluating the
 * variables and the scenario's outcome formula (a weighted sum of variables).
 */

export type Variable = {
  key: string;
  label: string;
  low: number;
  base: number;
  high: number;
};

export type Dependency = {
  /** Variable whose value is changed */
  from: string;
  /** Variable that moves with it */
  to: string;
  /** Multiplier applied to the change in `from` relative to its base value */
  weight: number;
};

export type OutcomeTerm = { variable: string; weight: number };

export type ScenarioModel = {
  variables: Variable[];
  dependencies: Dependency[];
  /** Outcome = sum(weight * value of variable). */
  outcome: OutcomeTerm[];
  /** Variable overrides for this scenario (key -> value). Missing keys use base. */
  overrides: Record<string, number>;
};

export type SimulationResult = {
  kind: 'SIMULATION';
  reproducible: true;
  seed: number | null;
  runs: number;
  outcome: { value: number; low: number; high: number; mean: number; p10: number; p90: number };
  variables: Record<string, number>;
  assumptions: string[];
  limitations: string[];
};

export class ModelError extends Error {}

/** Deterministic linear congruential generator, so seeded runs are reproducible across machines. */
export function seededRandom(seed: number): () => number {
  let state = (seed >>> 0) || 1;
  return () => {
    state = (Math.imul(state, 1664525) + 1013904223) >>> 0;
    return state / 0x100000000;
  };
}

function validate(model: ScenarioModel): Map<string, Variable> {
  const byKey = new Map<string, Variable>();
  for (const v of model.variables) {
    if (!v.key || !/^[a-z][a-z0-9_]{0,39}$/.test(v.key)) throw new ModelError(`Invalid variable key: "${v.key}"`);
    if (byKey.has(v.key)) throw new ModelError(`Duplicate variable key: "${v.key}"`);
    if (![v.low, v.base, v.high].every(Number.isFinite)) throw new ModelError(`Variable "${v.key}" must have finite numbers`);
    if (!(v.low <= v.base && v.base <= v.high)) throw new ModelError(`Variable "${v.key}" must satisfy low <= base <= high`);
    byKey.set(v.key, v);
  }
  for (const d of model.dependencies) {
    if (!byKey.has(d.from) || !byKey.has(d.to)) throw new ModelError(`Dependency references unknown variable`);
    if (d.from === d.to) throw new ModelError('A variable cannot depend on itself');
    if (!Number.isFinite(d.weight)) throw new ModelError('Dependency weight must be finite');
  }
  for (const t of model.outcome) {
    if (!byKey.has(t.variable)) throw new ModelError(`Outcome references unknown variable "${t.variable}"`);
    if (!Number.isFinite(t.weight)) throw new ModelError('Outcome weight must be finite');
  }
  for (const [key, value] of Object.entries(model.overrides)) {
    const v = byKey.get(key);
    if (!v) throw new ModelError(`Override references unknown variable "${key}"`);
    if (!Number.isFinite(value) || value < v.low || value > v.high) {
      throw new ModelError(`Override for "${key}" must be within its low..high range`);
    }
  }
  assertAcyclic(model.dependencies);
  return byKey;
}

/** Dependencies must form a DAG so propagation terminates and is order-independent. */
function assertAcyclic(deps: Dependency[]) {
  const adj = new Map<string, string[]>();
  for (const d of deps) adj.set(d.from, [...(adj.get(d.from) ?? []), d.to]);
  const state = new Map<string, 'visiting' | 'done'>();
  const visit = (node: string) => {
    const s = state.get(node);
    if (s === 'visiting') throw new ModelError('Dependencies must not contain cycles');
    if (s === 'done') return;
    state.set(node, 'visiting');
    for (const next of adj.get(node) ?? []) visit(next);
    state.set(node, 'done');
  };
  for (const node of adj.keys()) visit(node);
}

/**
 * Resolve every variable value for a given input vector. An override on a variable is
 * propagated to its dependents as weight * (override - base), clamped to the dependent's range.
 */
export function resolveValues(model: ScenarioModel, byKey: Map<string, Variable>): Record<string, number> {
  const values: Record<string, number> = {};
  for (const v of byKey.values()) values[v.key] = v.base;
  for (const [key, value] of Object.entries(model.overrides)) values[key] = value;

  // Topological propagation: process overridden sources first, then dependents in order.
  const order = topoOrder(model.dependencies, [...byKey.keys()]);
  for (const node of order) {
    for (const d of model.dependencies) {
      if (d.from !== node) continue;
      const src = byKey.get(d.from)!;
      const dst = byKey.get(d.to)!;
      const delta = (values[d.from] - src.base) * d.weight;
      values[d.to] = clamp(values[d.to] + delta, dst.low, dst.high);
    }
  }
  return values;
}

function topoOrder(deps: Dependency[], keys: string[]): string[] {
  const indeg = new Map<string, number>(keys.map(k => [k, 0]));
  for (const d of deps) indeg.set(d.to, (indeg.get(d.to) ?? 0) + 1);
  const queue = keys.filter(k => (indeg.get(k) ?? 0) === 0);
  const out: string[] = [];
  while (queue.length) {
    const n = queue.shift()!;
    out.push(n);
    for (const d of deps) {
      if (d.from !== n) continue;
      const left = (indeg.get(d.to) ?? 1) - 1;
      indeg.set(d.to, left);
      if (left === 0) queue.push(d.to);
    }
  }
  return out;
}

const clamp = (x: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, x));

function evaluateOutcome(model: ScenarioModel, values: Record<string, number>): number {
  return model.outcome.reduce((sum, t) => sum + t.weight * (values[t.variable] ?? 0), 0);
}

/**
 * Run a reproducible simulation. Each run samples every variable uniformly within its
 * low..high range (overrides are held fixed), resolves dependencies, and evaluates the
 * outcome. The same model, runs and seed always produce the same result.
 */
export function simulate(model: ScenarioModel, options: { runs?: number; seed?: number } = {}): SimulationResult {
  const byKey = validate(model);
  const runs = options.runs ?? 1000;
  if (!Number.isInteger(runs) || runs < 1 || runs > 100000) throw new ModelError('runs must be an integer from 1 to 100000');
  const seed = options.seed ?? null;
  const rand = seededRandom(seed ?? 12345);

  const deterministic = resolveValues(model, byKey);
  const value = evaluateOutcome(model, deterministic);

  const samples: number[] = [];
  for (let i = 0; i < runs; i++) {
    const draw: Record<string, number> = {};
    for (const v of byKey.values()) {
      draw[v.key] = Object.prototype.hasOwnProperty.call(model.overrides, v.key)
        ? model.overrides[v.key]
        : v.low + (v.high - v.low) * rand();
    }
    const resolved = resolveValues({ ...model, overrides: draw }, byKey);
    samples.push(evaluateOutcome(model, resolved));
  }
  samples.sort((a, b) => a - b);
  const mean = samples.reduce((s, x) => s + x, 0) / samples.length;
  const pct = (p: number) => samples[Math.min(samples.length - 1, Math.floor(p * samples.length))];

  return {
    kind: 'SIMULATION',
    reproducible: true,
    seed,
    runs,
    outcome: {
      value,
      low: samples[0],
      high: samples[samples.length - 1],
      mean,
      p10: pct(0.1),
      p90: pct(0.9),
    },
    variables: deterministic,
    assumptions: [
      'Each variable is sampled uniformly between its low and high values unless overridden.',
      'Dependencies are linear and propagate changes relative to each variable base value.',
      'The outcome is a fixed weighted sum of variable values.',
    ],
    limitations: [
      'This is a simulation of a user-defined model, not a prediction of real-world events.',
      'Uniform sampling and linear dependencies are simplifications and may not reflect reality.',
      'Results are only as reliable as the input ranges and weights supplied by the user.',
    ],
  };
}

/**
 * Sensitivity analysis: how much the outcome moves when each variable goes from low to high,
 * holding all others at their base value. Sorted by absolute swing, largest first.
 */
export function sensitivity(model: ScenarioModel): { variable: string; swing: number }[] {
  const byKey = validate(model);
  const results: { variable: string; swing: number }[] = [];
  for (const v of byKey.values()) {
    const lo = outcomeWith(model, byKey, v.key, v.low);
    const hi = outcomeWith(model, byKey, v.key, v.high);
    results.push({ variable: v.key, swing: Math.abs(hi - lo) });
  }
  return results.sort((a, b) => b.swing - a.swing || a.variable.localeCompare(b.variable));
}

function outcomeWith(model: ScenarioModel, byKey: Map<string, Variable>, key: string, value: number): number {
  const m: ScenarioModel = { ...model, overrides: { ...model.overrides, [key]: value } };
  return evaluateOutcome(m, resolveValues(m, byKey));
}

/** Compare scenarios: deterministic outcome of each, and the difference from the first. */
export function compareScenarios(
  scenarios: { name: string; model: ScenarioModel }[],
): { name: string; outcome: number; deltaFromFirst: number }[] {
  if (scenarios.length === 0) return [];
  const results = scenarios.map(s => {
    const byKey = validate(s.model);
    return { name: s.name, outcome: evaluateOutcome(s.model, resolveValues(s.model, byKey)) };
  });
  const first = results[0].outcome;
  return results.map(r => ({ ...r, deltaFromFirst: r.outcome - first }));
}

/** Simple risk register score: probability (0..1) times impact (1..5). Both are user-supplied estimates. */
export function riskScore(probability: number, impact: number): number {
  if (!Number.isFinite(probability) || probability < 0 || probability > 1) throw new ModelError('probability must be 0..1');
  if (!Number.isFinite(impact) || impact < 1 || impact > 5) throw new ModelError('impact must be 1..5');
  return Math.round(probability * impact * 100) / 100;
}
