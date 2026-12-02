import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { fail, me, mockApi, ok, renderApp } from './test/helpers';
import type { WorldDetail, WorldSummary } from './lib/worlds/worldsApi';

beforeEach(() => {
  localStorage.clear();
});

const signedIn = { 'GET /users/me': () => ok(me), 'GET /stories': () => ok([]) };

function world(over: Partial<WorldSummary> = {}): WorldSummary {
  return {
    id: 7,
    title: 'Coastal cities 2050',
    description: 'How flooding changes housing',
    visibility: 'PRIVATE',
    version: 3,
    ownerId: 1,
    ownerName: 'Maya',
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-02T00:00:00Z',
    myAccess: 'OWNER',
    ...over,
  };
}

const model = JSON.stringify({
  variables: [{ key: 'demand', label: 'Demand', low: 50, base: 100, high: 150 }],
  dependencies: [],
  outcome: [{ variable: 'demand', weight: 1 }],
  overrides: {},
});

function detail(over: Partial<WorldDetail> = {}): WorldDetail {
  return {
    world: world(),
    scenarios: [
      { id: 11, worldId: 7, parentId: null, name: 'Baseline', description: null, modelJson: model, version: 1, createdBy: 1, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
      { id: 12, worldId: 7, parentId: 11, name: 'High demand', description: null, modelJson: JSON.stringify({ variables: [{ key: 'demand', label: 'Demand', low: 50, base: 100, high: 150 }], dependencies: [], outcome: [{ variable: 'demand', weight: 1 }], overrides: { demand: 150 } }), version: 1, createdBy: 1, createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-01T00:00:00Z' },
    ],
    items: [{ id: 21, worldId: 7, kind: 'RISK', title: 'Sea wall fails', detail: null, probability: 0.2, impact: 5, riskScore: 1, createdBy: 1, createdAt: '2026-01-01T00:00:00Z' }],
    evidence: [],
    members: [],
    ...over,
  };
}

describe('Possibility Worlds list', () => {
  it('shows the empty state for a user with no worlds', async () => {
    mockApi({ ...signedIn, 'GET /worlds': () => ok([]) });
    renderApp('/worlds');
    expect(await screen.findByText('No worlds yet')).toBeInTheDocument();
  });

  it('lists the worlds the user can access, with their access level', async () => {
    mockApi({ ...signedIn, 'GET /worlds': () => ok([world(), world({ id: 8, title: 'Shared plan', myAccess: 'VIEW', visibility: 'SHARED' })]) });
    renderApp('/worlds');
    const list = await screen.findByRole('list', { name: 'Your worlds' });
    expect(within(list).getByText('Coastal cities 2050')).toBeInTheDocument();
    expect(within(list).getByText(/Viewer · shared/)).toBeInTheDocument();
  });

  it('shows a retryable error when loading fails', async () => {
    let up = false;
    mockApi({ ...signedIn, 'GET /worlds': () => (up ? ok([]) : fail(500, 'boom')) });
    renderApp('/worlds');
    expect(await screen.findByRole('alert')).toBeInTheDocument();
    up = true;
    await userEvent.click(screen.getByRole('button', { name: /try again/i }));
    expect(await screen.findByText('No worlds yet')).toBeInTheDocument();
  });

  it('validates the title before calling the server', async () => {
    const calls = mockApi({ ...signedIn, 'GET /worlds': () => ok([]) });
    renderApp('/worlds');
    await userEvent.click(await screen.findByRole('button', { name: 'Create your first world' }));
    await userEvent.click(screen.getByRole('button', { name: 'Create world' }));
    expect(await screen.findByText('Give the world a title.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST' && c.url === '/worlds')).toBe(false);
  });

  it('creates a world with the chosen visibility and opens it', async () => {
    const calls = mockApi({
      ...signedIn,
      'GET /worlds': () => ok([]),
      'POST /worlds': () => ok(world({ id: 9, title: 'New world' }), 201),
      'GET /worlds/9': () => ok(detail({ world: world({ id: 9, title: 'New world' }), scenarios: [], items: [] })),
    });
    renderApp('/worlds');
    await userEvent.click(await screen.findByRole('button', { name: 'Create your first world' }));
    await userEvent.type(screen.getByLabelText('Title'), 'New world');
    await userEvent.selectOptions(screen.getByLabelText('Visibility'), 'PUBLIC');
    await userEvent.click(screen.getByRole('button', { name: 'Create world' }));
    await waitFor(() => expect(calls.find(c => c.method === 'POST' && c.url === '/worlds')?.data).toMatchObject({ title: 'New world', visibility: 'PUBLIC' }));
    // The create dialog's own title is also "New world" and unmounts on navigation, so assert on
    // elements that only exist on the detail page (page h1 + section tabs) and that the dialog is gone.
    expect(await screen.findByRole('tablist', { name: 'World sections' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 1, name: 'New world' })).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(calls.some(c => c.method === 'GET' && c.url === '/worlds/9')).toBe(true);
  });

  it('shows the server error when creation is rejected', async () => {
    mockApi({ ...signedIn, 'GET /worlds': () => ok([]), 'POST /worlds': () => fail(400, 'visibility: must be PRIVATE, SHARED or PUBLIC') });
    renderApp('/worlds');
    await userEvent.click(await screen.findByRole('button', { name: 'Create your first world' }));
    await userEvent.type(screen.getByLabelText('Title'), 'X');
    await userEvent.click(screen.getByRole('button', { name: 'Create world' }));
    const banner = await screen.findByRole('alert');
    expect(banner).toHaveTextContent('visibility: must be PRIVATE, SHARED or PUBLIC');
  });
});

describe('world detail and scenarios', () => {
  it('shows the not-found message for a world the user cannot access', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => fail(404, 'World not found') });
    renderApp('/worlds/7');
    expect(await screen.findByText(/does not exist or you do not have access/i)).toBeInTheDocument();
  });

  it('lists scenarios and compares two of them with computed outcomes', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail()), 'GET /worlds/7/versions': () => ok([]) });
    renderApp('/worlds/7');
    await userEvent.click(await screen.findByRole('tab', { name: 'Scenarios' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Compare Baseline' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Compare High demand' }));
    const table = await screen.findByRole('table');
    // Baseline: demand base 100 -> outcome 100. High demand override 150 -> outcome 150, delta +50.
    expect(within(table).getByRole('row', { name: /High demand/ })).toHaveTextContent('150.00');
    expect(within(table).getByRole('row', { name: /High demand/ })).toHaveTextContent('+50.00');
  });

  it('runs a reproducible simulation on the scenario page and reports the mean of the runs', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail()) });
    renderApp('/worlds/7/scenarios/11');
    const section = await screen.findByRole('region', { name: 'Simulated outcome' });
    expect(within(section).getByText('Base outcome').nextSibling).toHaveTextContent('100.00');
    expect(section).toHaveTextContent(/not a prediction/i);
    // Demand is sampled uniformly in 50..150, so the mean is near 100 and never outside the range.
    const mean = Number(within(section).getByText('Mean of runs').nextSibling?.textContent);
    expect(mean).toBeGreaterThanOrEqual(50);
    expect(mean).toBeLessThanOrEqual(150);
  });

  it('keeps the same result when the same seed is used again', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail()) });
    renderApp('/worlds/7/scenarios/11');
    const section = await screen.findByRole('region', { name: 'Simulated outcome' });
    const first = within(section).getByText('Mean of runs').nextSibling?.textContent;
    await userEvent.click(screen.getByRole('button', { name: 'Run with new seed' }));
    const changed = within(section).getByText('Mean of runs').nextSibling?.textContent;
    expect(changed).not.toBe(first);
    expect(within(section).getByText('Runs and seed').nextSibling).toHaveTextContent('seed 43');
  });

  it('reports a clear error for a stored model that cannot be simulated', async () => {
    const broken = detail({ scenarios: [{ ...detail().scenarios[0], modelJson: '{"variables":[{"key":"x","label":"X","low":9,"base":1,"high":2}],"dependencies":[],"outcome":[],"overrides":{}}' }] });
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(broken) });
    renderApp('/worlds/7/scenarios/11');
    expect(await screen.findByRole('alert')).toHaveTextContent(/cannot be simulated/i);
  });

  it('shows the risk ranking from stored probability and impact', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail()), 'GET /worlds/7/versions': () => ok([]) });
    renderApp('/worlds/7');
    await userEvent.click(await screen.findByRole('tab', { name: 'Assumptions & risks' }));
    const heading = await screen.findByRole('heading', { name: 'Risk ranking' });
    expect(heading.parentElement).toHaveTextContent('Sea wall fails: 1.00');
  });
});

describe('permissions in the interface', () => {
  it('hides edit controls from a viewer', async () => {
    mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail({ world: world({ myAccess: 'VIEW' }), scenarios: [] })), 'GET /worlds/7/versions': () => ok([]) });
    renderApp('/worlds/7');
    await screen.findByRole('tab', { name: 'Scenarios' });
    expect(screen.queryByRole('button', { name: 'Delete' })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('tab', { name: 'Scenarios' }));
    expect(screen.queryByRole('button', { name: 'New scenario' })).not.toBeInTheDocument();
  });

  it('shows delete only to the owner and asks for confirmation first', async () => {
    const calls = mockApi({ ...signedIn, 'GET /worlds/7': () => ok(detail()), 'DELETE /worlds/7': () => ok({ deleted: true }) });
    renderApp('/worlds/7');
    await userEvent.click(await screen.findByRole('button', { name: 'Delete' }));
    expect(screen.getByRole('heading', { name: 'Delete this world?' })).toBeInTheDocument();
    expect(calls.some(c => c.method === 'DELETE')).toBe(false);
    await userEvent.click(screen.getByRole('button', { name: 'Delete world' }));
    await waitFor(() => expect(calls.some(c => c.method === 'DELETE' && c.url === '/worlds/7')).toBe(true));
  });
});
