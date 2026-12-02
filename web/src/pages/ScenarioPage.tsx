import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import Banner from '../components/Banner';
import Button from '../components/Button';
import { ErrorState, LoadingState } from '../components/States';
import { parseModel } from '../components/worlds/model';
import { getErrorMessage } from '../lib/api';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { simulate, sensitivity, type SimulationResult } from '../lib/worlds/simulation';
import { worldsApi, type ScenarioDto } from '../lib/worlds/worldsApi';
import PageHeader from './PageHeader';

/**
 * One scenario: its model, a reproducible simulation run from a seed, sensitivity analysis and the
 * risk-and-uncertainty statement. Results are computed in the browser from the stored model.
 */
export default function ScenarioPage() {
  const { worldId, scenarioId } = useParams();
  const wid = Number(worldId);
  const sid = Number(scenarioId);
  const [scenario, setScenario] = useState<ScenarioDto | null>(null);
  const [error, setError] = useState('');
  const [runs, setRuns] = useState(1000);
  const [seed, setSeed] = useState(42);

  useDocumentTitle(scenario?.name ?? 'Scenario');

  useEffect(() => {
    let live = true;
    worldsApi.get(wid)
      .then(d => {
        if (!live) return;
        const found = d.scenarios.find(s => s.id === sid);
        if (!found) setError('This scenario does not exist in this world.');
        else setScenario(found);
      })
      .catch(e => { if (live) setError(getErrorMessage(e, 'Could not load this scenario.')); });
    return () => { live = false; };
  }, [wid, sid]);

  type Analysis =
    | { ok: true; result: SimulationResult; sensitivity: ReturnType<typeof sensitivity> }
    | { ok: false; error: string };

  const analysis = useMemo((): Analysis | null => {
    if (!scenario) return null;
    try {
      const model = parseModel(scenario.modelJson);
      const result = simulate(model, { runs, seed });
      return { ok: true, result, sensitivity: sensitivity(model) };
    } catch (e) {
      return { ok: false, error: (e as Error).message };
    }
  }, [scenario, runs, seed]);

  if (error) return <section className="page"><ErrorState message={error} /></section>;
  if (!scenario) return <section className="page"><LoadingState message="Loading scenario…" /></section>;

  return (
    <section className="page">
      <PageHeader back title={scenario.name} subtitle={scenario.description ?? 'Scenario simulation'} />
      <p className="simulation-note"><Link to={`/worlds/${wid}`}>Back to the world</Link></p>

      <div className="world-section">
        <div className="world-row">
          <div className="world-row-text">
            <p className="world-row-title">Run settings</p>
            <p className="world-row-meta">The same runs and seed always give the same result.</p>
          </div>
          <label>
            <span className="field-label">Runs</span>
            <input className="input" type="number" min={1} max={100000} value={runs}
              onChange={e => setRuns(Math.min(100000, Math.max(1, Math.floor(Number(e.target.value) || 1))))} />
          </label>
          <label>
            <span className="field-label">Seed</span>
            <input className="input" type="number" value={seed} onChange={e => setSeed(Math.floor(Number(e.target.value) || 0))} />
          </label>
          <Button variant="secondary" onClick={() => setSeed(s => s + 1)}>Run with new seed</Button>
        </div>

        {analysis && !analysis.ok ? <Banner text={`This model cannot be simulated: ${analysis.error}`} /> : null}

        {analysis && analysis.ok ? (
          <>
            <section className="simulation-result" aria-labelledby="sim-heading">
              <h2 id="sim-heading" className="world-card-title">Simulated outcome</h2>
              <p className="simulation-note">
                A simulation of this user-defined model, not a prediction. Inputs are sampled uniformly within their ranges.
              </p>
              <dl>
                <dt>Base outcome</dt><dd>{analysis.result.outcome.value.toFixed(2)}</dd>
                <dt>Mean of runs</dt><dd>{analysis.result.outcome.mean.toFixed(2)}</dd>
                <dt>10th percentile</dt><dd>{analysis.result.outcome.p10.toFixed(2)}</dd>
                <dt>90th percentile</dt><dd>{analysis.result.outcome.p90.toFixed(2)}</dd>
                <dt>Lowest / highest</dt><dd>{analysis.result.outcome.low.toFixed(2)} to {analysis.result.outcome.high.toFixed(2)}</dd>
                <dt>Runs and seed</dt><dd>{analysis.result.runs} runs, seed {analysis.result.seed}</dd>
              </dl>
            </section>

            <section className="simulation-result" aria-labelledby="sens-heading">
              <h2 id="sens-heading" className="world-card-title">Sensitivity</h2>
              <p className="simulation-note">How much the outcome moves when each variable goes from its low to its high value.</p>
              {analysis.sensitivity.length === 0 ? <p>No variables to analyse.</p> : (
                <ol>
                  {analysis.sensitivity.map(s => <li key={s.variable}>{s.variable}: swing of {s.swing.toFixed(2)}</li>)}
                </ol>
              )}
            </section>

            <section className="simulation-result" aria-labelledby="assump-heading">
              <h2 id="assump-heading" className="world-card-title">Assumptions and limitations</h2>
              <h3 className="field-label">Assumptions</h3>
              <ul>{analysis.result.assumptions.map(a => <li key={a}>{a}</li>)}</ul>
              <h3 className="field-label">Limitations</h3>
              <ul>{analysis.result.limitations.map(l => <li key={l}>{l}</li>)}</ul>
            </section>
          </>
        ) : null}
      </div>
    </section>
  );
}
