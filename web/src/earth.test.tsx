import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { fail, me, mockApi, ok, renderApp } from './test/helpers';
import type { ImpactDto, Level, MissionDetail, MissionSummary } from './lib/earth/earthApi';

beforeEach(() => {
  localStorage.clear();
});

const signedIn = { 'GET /users/me': () => ok(me), 'GET /stories': () => ok([]) };

function mission(over: Partial<MissionSummary> = {}): MissionSummary {
  return { id: 5, title: 'River clean-up', summary: 'Clean the river', kind: 'MISSION', topic: 'water', regionText: 'Coimbatore', status: 'ACTIVE', visibility: 'PUBLIC', ownerId: 9, ownerUsername: 'owner9', createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-02T00:00:00Z', myLevel: 'READER', version: 0, ...over };
}
function detail(level: Level, over: Partial<MissionDetail> = {}): MissionDetail {
  return {
    mission: mission({ myLevel: level }), members: [{ userId: 9, username: 'owner9', displayName: 'Owner', role: 'OWNER' }], milestones: [],
    progress: { done: 0, total: 0, hasData: false, percent: 0 }, impactTotals: [], integrityNote: 'Figures marked Reported are claims by participants and are not independently verified.', ...over,
  };
}
function impact(over: Partial<ImpactDto> = {}): ImpactDto {
  return { id: 70, category: 'trees', value: 120, unit: 'count', method: 'Site visit', source: null, measuredOn: null, status: 'REPORTED', statusLabel: '', explanation: 'Counted by volunteers', reportedBy: 2, reportedByUsername: 'sam', verifiedBy: null, verifiedAt: null, evidenceIds: [31], createdAt: '2026-01-03T00:00:00Z', ...over };
}
const evidenceRow = { id: 31, label: 'Photo log', url: 'https://example.org/p', note: null, collectedOn: null, submittedBy: 2, submittedByUsername: 'sam', createdAt: '2026-01-03T00:00:00Z' };

describe('Mission Earth list', () => {
  it('shows the empty state', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions': () => ok([]) });
    renderApp('/earth');
    expect(await screen.findByText('No missions yet')).toBeInTheDocument();
  });

  it('lists missions and links to them', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions': () => ok([mission()]) });
    renderApp('/earth');
    expect(await screen.findByRole('link', { name: /River clean-up/ })).toHaveAttribute('href', '/earth/5');
  });

  it('validates the title before sending', async () => {
    const calls = mockApi({ ...signedIn, 'GET /earth/missions': () => ok([]) });
    renderApp('/earth');
    await userEvent.click(await screen.findByRole('button', { name: 'Create the first mission' }));
    await userEvent.click(screen.getByRole('button', { name: 'Create mission' }));
    expect(await screen.findByText('Give the mission a title.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });
});

describe('Mission page', () => {
  it('shows the honesty note and a Join button to a public reader, with no contribution forms', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions/5': () => ok(detail('READER')), 'GET /earth/missions/5/evidence': () => ok([]) });
    renderApp('/earth/5');
    expect(await screen.findByRole('note')).toHaveTextContent('not independently verified');
    expect(screen.getByRole('button', { name: 'Join mission' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('tab', { name: 'Evidence' }));
    expect(await screen.findByText('Join this mission to add evidence.')).toBeInTheDocument();
    expect(screen.queryByRole('form', { name: 'Add evidence' })).not.toBeInTheDocument();
  });

  it('says so when the mission is not visible', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions/5': () => fail(404, 'Mission not found') });
    renderApp('/earth/5');
    expect(await screen.findByText(/does not exist or you do not have access/)).toBeInTheDocument();
  });

  it('shows no progress figure when there are no milestones', async () => {
    mockApi({ ...signedIn, 'GET /earth/missions/5': () => ok(detail('MEMBER')) });
    renderApp('/earth/5');
    expect(await screen.findByText(/there is no progress figure/)).toBeInTheDocument();
  });

  it('keeps impact totals separate by status', async () => {
    mockApi({
      ...signedIn,
      'GET /earth/missions/5': () => ok(detail('MEMBER', { impactTotals: [
        { category: 'trees', unit: 'count', status: 'REPORTED', statusLabel: '', total: 120 },
        { category: 'trees', unit: 'count', status: 'VERIFIED', statusLabel: '', total: 50 },
      ] })),
    });
    renderApp('/earth/5');
    const table = await screen.findByRole('table', { name: 'Impact totals by status' });
    expect(within(table).getByText('Reported (not independently verified)')).toBeInTheDocument();
    expect(within(table).getByText('Verified by a reviewer')).toBeInTheDocument();
    expect(within(table).getAllByRole('row')).toHaveLength(3);
  });
});

describe('Evidence and impact', () => {
  it('rejects an http evidence link without calling the server', async () => {
    const calls = mockApi({ ...signedIn, 'GET /earth/missions/5': () => ok(detail('MEMBER')), 'GET /earth/missions/5/evidence': () => ok([]) });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Evidence' }));
    await userEvent.type(await screen.findByLabelText('Name'), 'Report');
    await userEvent.type(screen.getByLabelText('Link (https only, optional)'), 'http://example.org');
    await userEvent.click(screen.getByRole('button', { name: 'Add evidence' }));
    expect(await screen.findByText('A link must start with https://')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });

  it('requires a method for an estimate', async () => {
    const calls = mockApi({ ...signedIn, 'GET /earth/missions/5': () => ok(detail('MEMBER')), 'GET /earth/missions/5/impacts': () => ok([]), 'GET /earth/missions/5/evidence': () => ok([]) });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Impact' }));
    await userEvent.type(await screen.findByLabelText('What was measured'), 'trees');
    await userEvent.type(screen.getByLabelText('Value'), '40');
    await userEvent.type(screen.getByLabelText('Unit'), 'count');
    await userEvent.type(screen.getByLabelText('How was it obtained?'), 'Model');
    await userEvent.click(screen.getByLabelText(/This is an estimate/));
    await userEvent.click(screen.getByRole('button', { name: 'Report figure' }));
    expect(await screen.findByText('An estimate must state its method.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });

  it('groups figures by status with honest labels', async () => {
    mockApi({
      ...signedIn,
      'GET /earth/missions/5': () => ok(detail('MEMBER')),
      'GET /earth/missions/5/impacts': () => ok([impact({ id: 1 }), impact({ id: 2, status: 'VERIFIED', verifiedAt: '2026-02-01T00:00:00Z', category: 'litter' }), impact({ id: 3, status: 'ESTIMATED', category: 'co2' })]),
      'GET /earth/missions/5/evidence': () => ok([evidenceRow]),
    });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Impact' }));
    expect(await screen.findByRole('region', { name: 'Reported (not independently verified) figures' })).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Estimate (not measured) figures' })).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Verified by a reviewer figures' })).toBeInTheDocument();
  });

  it('offers Verify only to a reviewer, for another person\'s figure with evidence', async () => {
    mockApi({
      ...signedIn,
      'GET /earth/missions/5': () => ok(detail('REVIEWER')),
      'GET /earth/missions/5/impacts': () => ok([impact({ id: 1, reportedBy: 2 }), impact({ id: 2, reportedBy: me.id, category: 'mine' }), impact({ id: 3, reportedBy: 2, evidenceIds: [], category: 'noevidence' })]),
      'GET /earth/missions/5/evidence': () => ok([evidenceRow]),
    });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Impact' }));
    const own = await screen.findByRole('article', { name: /mine/ });
    expect(within(own).queryByRole('button', { name: 'Verify' })).not.toBeInTheDocument();
    expect(within(screen.getByRole('article', { name: /noevidence/ })).queryByRole('button', { name: 'Verify' })).not.toBeInTheDocument();
    expect(within(screen.getByRole('article', { name: /trees/ })).getByRole('button', { name: 'Verify' })).toBeInTheDocument();
  });

  it('never shows Verify to an owner who is not a reviewer', async () => {
    mockApi({
      ...signedIn,
      'GET /earth/missions/5': () => ok(detail('OWNER')),
      'GET /earth/missions/5/impacts': () => ok([impact()]),
      'GET /earth/missions/5/evidence': () => ok([evidenceRow]),
    });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Impact' }));
    await screen.findByRole('article', { name: /trees/ });
    expect(screen.queryByRole('button', { name: 'Verify' })).not.toBeInTheDocument();
  });

  it('sends the verification decision and reloads', async () => {
    let verified = false;
    const calls = mockApi({
      ...signedIn,
      'GET /earth/missions/5': () => ok(detail('REVIEWER')),
      'GET /earth/missions/5/impacts': () => ok([impact({ status: verified ? 'VERIFIED' : 'REPORTED', verifiedAt: verified ? '2026-02-01T00:00:00Z' : null })]),
      'GET /earth/missions/5/evidence': () => ok([evidenceRow]),
      'POST /earth/missions/5/impacts/70/review': () => { verified = true; return ok(impact({ status: 'VERIFIED' })); },
    });
    renderApp('/earth/5');
    await userEvent.click(await screen.findByRole('tab', { name: 'Impact' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Verify' }));
    await waitFor(() => expect(calls.some(c => c.method === 'POST' && c.url.endsWith('/impacts/70/review'))).toBe(true));
    expect(await screen.findByRole('region', { name: 'Verified by a reviewer figures' })).toBeInTheDocument();
  });
});
