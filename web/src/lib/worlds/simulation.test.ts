import { describe, expect, it } from 'vitest';
import { ModelError, compareScenarios, riskScore, sensitivity, seededRandom, simulate, type ScenarioModel } from './simulation';

const base: ScenarioModel = {
  variables: [
    { key: 'demand', label: 'Demand', low: 50, base: 100, high: 150 },
    { key: 'price', label: 'Price', low: 5, base: 10, high: 20 },
  ],
  dependencies: [],
  outcome: [
    { variable: 'demand', weight: 1 },
    { variable: 'price', weight: 2 },
  ],
  overrides: {},
};

describe('seededRandom', () => {
  it('produces the same sequence for the same seed', () => {
    const a = seededRandom(42);
    const b = seededRandom(42);
    expect([a(), a(), a()]).toEqual([b(), b(), b()]);
  });

  it('produces values in [0, 1)', () => {
    const r = seededRandom(7);
    for (let i = 0; i < 1000; i++) {
      const x = r();
      expect(x).toBeGreaterThanOrEqual(0);
      expect(x).toBeLessThan(1);
    }
  });
});

describe('simulate', () => {
  it('is reproducible: same model, runs and seed give identical results', () => {
    const one = simulate(base, { runs: 500, seed: 99 });
    const two = simulate(base, { runs: 500, seed: 99 });
    expect(one).toEqual(two);
  });

  it('labels output as a simulation and reports assumptions and limitations', () => {
    const r = simulate(base, { runs: 10, seed: 1 });
    expect(r.kind).toBe('SIMULATION');
    expect(r.reproducible).toBe(true);
    expect(r.assumptions.length).toBeGreaterThan(0);
    expect(r.limitations.join(' ')).toMatch(/not a prediction/);
  });

  it('computes the deterministic base outcome from base values', () => {
    const r = simulate(base, { runs: 10, seed: 1 });
    // demand 100 * 1 + price 10 * 2 = 120
    expect(r.outcome.value).toBe(120);
    expect(r.variables).toEqual({ demand: 100, price: 10 });
  });

  it('keeps sampled outcomes inside the theoretical min and max', () => {
    const r = simulate(base, { runs: 2000, seed: 5 });
    // min = 50 + 10 = 60, max = 150 + 40 = 190
    expect(r.outcome.low).toBeGreaterThanOrEqual(60);
    expect(r.outcome.high).toBeLessThanOrEqual(190);
    expect(r.outcome.p10).toBeLessThanOrEqual(r.outcome.p90);
  });

  it('holds overridden variables fixed during sampling', () => {
    const fixed: ScenarioModel = { ...base, overrides: { demand: 80 } };
    const r = simulate(fixed, { runs: 300, seed: 3 });
    // demand fixed at 80, price sampled in 5..20 -> outcome in [80 + 10, 80 + 40]
    expect(r.outcome.low).toBeGreaterThanOrEqual(90);
    expect(r.outcome.high).toBeLessThanOrEqual(120);
    expect(r.variables.demand).toBe(80);
  });

  it('propagates dependencies relative to base value and clamps to range', () => {
    const dep: ScenarioModel = {
      ...base,
      dependencies: [{ from: 'price', to: 'demand', weight: -2 }],
      overrides: { price: 15 }, // +5 vs base 10 -> demand moves by -10
    };
    const r = simulate(dep, { runs: 1, seed: 1 });
    expect(r.variables.demand).toBe(90);
    expect(r.variables.price).toBe(15);
  });

  it('clamps dependent values to their low..high range', () => {
    const dep: ScenarioModel = {
      ...base,
      dependencies: [{ from: 'price', to: 'demand', weight: -100 }],
      overrides: { price: 20 },
    };
    const r = simulate(dep, { runs: 1, seed: 1 });
    expect(r.variables.demand).toBe(50); // clamped at low
  });

  it('rejects an invalid run count', () => {
    expect(() => simulate(base, { runs: 0 })).toThrow(ModelError);
    expect(() => simulate(base, { runs: 1.5 })).toThrow(ModelError);
    expect(() => simulate(base, { runs: 200000 })).toThrow(ModelError);
  });
});

describe('model validation', () => {
  it('rejects low > base', () => {
    const bad: ScenarioModel = { ...base, variables: [{ key: 'x', label: 'X', low: 5, base: 1, high: 9 }], outcome: [] };
    expect(() => simulate(bad, { runs: 1 })).toThrow(/low <= base <= high/);
  });

  it('rejects a variable key with invalid characters', () => {
    const bad: ScenarioModel = { ...base, variables: [{ key: 'Bad Key', label: 'X', low: 0, base: 1, high: 2 }], outcome: [] };
    expect(() => simulate(bad, { runs: 1 })).toThrow(/Invalid variable key/);
  });

  it('rejects duplicate variable keys', () => {
    const v = { key: 'a', label: 'A', low: 0, base: 1, high: 2 };
    expect(() => simulate({ ...base, variables: [v, v], outcome: [] }, { runs: 1 })).toThrow(/Duplicate/);
  });

  it('rejects outcome terms that reference unknown variables', () => {
    expect(() => simulate({ ...base, outcome: [{ variable: 'ghost', weight: 1 }] }, { runs: 1 })).toThrow(/unknown variable/);
  });

  it('rejects overrides outside the variable range', () => {
    expect(() => simulate({ ...base, overrides: { demand: 999 } }, { runs: 1 })).toThrow(/within its low..high/);
  });

  it('rejects non-finite values', () => {
    const bad: ScenarioModel = { ...base, variables: [{ key: 'x', label: 'X', low: 0, base: NaN, high: 2 }], outcome: [] };
    expect(() => simulate(bad, { runs: 1 })).toThrow(/finite/);
  });

  it('rejects dependency cycles', () => {
    const cyc: ScenarioModel = {
      ...base,
      dependencies: [
        { from: 'demand', to: 'price', weight: 1 },
        { from: 'price', to: 'demand', weight: 1 },
      ],
    };
    expect(() => simulate(cyc, { runs: 1 })).toThrow(/cycles/);
  });

  it('rejects self-dependencies', () => {
    expect(() => simulate({ ...base, dependencies: [{ from: 'demand', to: 'demand', weight: 1 }] }, { runs: 1 })).toThrow(/itself/);
  });
});

describe('sensitivity', () => {
  it('ranks variables by outcome swing, largest first', () => {
    // demand swing = 100 (50..150, weight 1); price swing = 30 (5..20, weight 2)
    const s = sensitivity(base);
    expect(s[0]).toEqual({ variable: 'demand', swing: 100 });
    expect(s[1]).toEqual({ variable: 'price', swing: 30 });
  });
});

describe('compareScenarios', () => {
  it('reports each outcome and the difference from the first scenario', () => {
    const r = compareScenarios([
      { name: 'Baseline', model: base },
      { name: 'High demand', model: { ...base, overrides: { demand: 150 } } },
    ]);
    expect(r[0]).toEqual({ name: 'Baseline', outcome: 120, deltaFromFirst: 0 });
    expect(r[1]).toEqual({ name: 'High demand', outcome: 170, deltaFromFirst: 50 });
  });

  it('returns an empty list for no scenarios', () => {
    expect(compareScenarios([])).toEqual([]);
  });
});

describe('riskScore', () => {
  it('multiplies probability by impact', () => {
    expect(riskScore(0.5, 4)).toBe(2);
  });

  it('rejects out-of-range inputs', () => {
    expect(() => riskScore(1.2, 3)).toThrow(ModelError);
    expect(() => riskScore(0.5, 6)).toThrow(ModelError);
  });
});
