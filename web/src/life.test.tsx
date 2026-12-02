import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { fail, me, mockApi, ok, renderApp } from './test/helpers';
import type { Dashboard, JourneyDetail, JourneySummary } from './lib/life/lifeApi';

beforeEach(() => {
  localStorage.clear();
});

const dash: Dashboard = { journeys: 1, openGoals: 2, achievedGoals: 1, upcomingMilestones: [] };
const signedIn = { 'GET /users/me': () => ok(me), 'GET /stories': () => ok([]), 'GET /life/dashboard': () => ok(dash) };

function journey(over: Partial<JourneySummary> = {}): JourneySummary {
  return { id: 5, title: 'Career switch', description: 'Move into design', visibility: 'PRIVATE', status: 'ACTIVE', ownerId: 1, myAccess: 'OWNER', createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-02T00:00:00Z', ...over };
}

function detail(access: JourneySummary['myAccess'] = 'OWNER'): JourneyDetail {
  return {
    journey: journey({ myAccess: access }),
    overallProgress: 40,
    branches: [
      { id: 1, parentId: null, kind: 'ACTUAL', title: 'Stay', description: null },
      { id: 2, parentId: null, kind: 'ALTERNATIVE', title: 'Switch', description: null },
    ],
    goals: [{ id: 9, branchId: null, category: 'CAREER', title: 'Build portfolio', description: null, status: 'OPEN', progress: 40, targetDate: null }],
    milestones: [], decisions: [], habits: [{ id: 3, title: 'Sketch daily', cadence: 'DAILY', currentStreak: 4, checkinsLast30Days: 12 }],
    reflections: [], members: [],
  };
}

describe('Life Branch list', () => {
  it('shows the empty state and summary', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys': () => ok([]) });
    renderApp('/life');
    expect(await screen.findByText('No journeys yet')).toBeInTheDocument();
    expect(screen.getByLabelText('Your Life Branch summary')).toHaveTextContent('2 open goals');
  });

  it('lists journeys returned by the API', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys': () => ok([journey()]) });
    renderApp('/life');
    expect(await screen.findByRole('link', { name: /Career switch/ })).toHaveAttribute('href', '/life/5');
  });

  it('shows an error with retry when loading fails', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys': () => fail(500, 'boom') });
    renderApp('/life');
    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /try again/i })).toBeInTheDocument();
  });

  it('validates the title before creating and does not call the API', async () => {
    const calls = mockApi({ ...signedIn, 'GET /life/journeys': () => ok([]) });
    renderApp('/life');
    await userEvent.click(await screen.findByRole('button', { name: 'Create your first journey' }));
    const dialog = await screen.findByRole('dialog');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Create journey' }));
    expect(await within(dialog).findByText('Give the journey a title.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });

  it('creates a journey and opens it', async () => {
    const calls = mockApi({
      ...signedIn,
      'GET /life/journeys': () => ok([]),
      'POST /life/journeys': () => ok(journey({ id: 8, title: 'Fitness' }), 201),
      'GET /life/journeys/8': () => ok({ ...detail(), journey: journey({ id: 8, title: 'Fitness' }) }),
    });
    renderApp('/life');
    await userEvent.click(await screen.findByRole('button', { name: 'Create your first journey' }));
    const dialog = await screen.findByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText('Title'), 'Fitness');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Create journey' }));
    await waitFor(() => expect(calls.find(c => c.method === 'POST')?.data).toMatchObject({ title: 'Fitness', visibility: 'PRIVATE' }));
    expect(await screen.findByRole('heading', { name: 'Fitness' })).toBeInTheDocument();
  });
});

describe('Life Branch journey page', () => {
  it('owner sees goals, habits and the add forms', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys/5': () => ok(detail('OWNER')) });
    renderApp('/life/5');
    expect(await screen.findByLabelText('Progress for Build portfolio')).toBeInTheDocument();
    expect(screen.getByText(/streak 4/)).toBeInTheDocument();
    expect(screen.getByRole('form', { name: 'Add goal' })).toBeInTheDocument();
    expect(screen.getByRole('form', { name: 'Share journey' })).toBeInTheDocument();
  });

  it('viewer sees content but no edit or sharing controls', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys/5': () => ok(detail('VIEW')) });
    renderApp('/life/5');
    expect(await screen.findByText(/Build portfolio/)).toBeInTheDocument();
    expect(screen.queryByRole('form', { name: 'Add goal' })).not.toBeInTheDocument();
    expect(screen.queryByRole('form', { name: 'Share journey' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /check in today/i })).not.toBeInTheDocument();
  });

  it('shows not-found style error for a hidden journey', async () => {
    mockApi({ ...signedIn, 'GET /life/journeys/5': () => fail(404, 'Journey not found') });
    renderApp('/life/5');
    expect(await screen.findByRole('alert')).toHaveTextContent(/not found/i);
  });

  it('rejects an unsafe attachment link without calling the API', async () => {
    const calls = mockApi({ ...signedIn, 'GET /life/journeys/5': () => ok(detail('OWNER')) });
    renderApp('/life/5');
    const form = await screen.findByRole('form', { name: 'Add reflection' });
    await userEvent.type(within(form).getByLabelText('Entry'), 'Thoughts');
    await userEvent.type(within(form).getByLabelText(/Attachment link/), 'javascript:alert(1)');
    await userEvent.click(within(form).getByRole('button', { name: 'Save entry' }));
    expect(await within(form).findByText(/uploaded file path or an https link/)).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });

  it('checks in a habit through the API and reloads', async () => {
    let streak = 4;
    const calls = mockApi({
      ...signedIn,
      'GET /life/journeys/5': () => ok({ ...detail('OWNER'), habits: [{ id: 3, title: 'Sketch daily', cadence: 'DAILY', currentStreak: streak, checkinsLast30Days: 12 }] }),
      'POST /life/habits/3/checkins': () => { streak = 5; return ok({ id: 3, title: 'Sketch daily', cadence: 'DAILY', currentStreak: 5, checkinsLast30Days: 13 }); },
    });
    renderApp('/life/5');
    await userEvent.click(await screen.findByRole('button', { name: /check in today/i }));
    expect(await screen.findByText(/streak 5/)).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST' && c.url === '/life/habits/3/checkins')).toBe(true);
  });

  it('surfaces a server error when sharing fails', async () => {
    mockApi({
      ...signedIn,
      'GET /life/journeys/5': () => ok(detail('OWNER')),
      'PUT /life/journeys/5/members/nobody': () => fail(404, 'User not found'),
    });
    renderApp('/life/5');
    const form = await screen.findByRole('form', { name: 'Share journey' });
    await userEvent.type(within(form).getByLabelText('Username to share with'), 'nobody');
    await userEvent.click(within(form).getByRole('button', { name: 'Share' }));
    expect(await screen.findByText(/Could not share with that user|User not found/)).toBeInTheDocument();
  });

  it('compares two branches and shows the table', async () => {
    mockApi({
      ...signedIn,
      'GET /life/journeys/5': () => ok(detail('OWNER')),
      'GET /life/journeys/5/compare': () => ok({
        a: { branchId: 1, title: 'Stay', kind: 'ACTUAL', goals: 1, goalsAchieved: 0, averageProgress: 20, milestones: 0, milestonesCompleted: 0, decisions: 0 },
        b: { branchId: 2, title: 'Switch', kind: 'ALTERNATIVE', goals: 3, goalsAchieved: 1, averageProgress: 60, milestones: 2, milestonesCompleted: 1, decisions: 1 },
      }),
    });
    renderApp('/life/5');
    await userEvent.selectOptions(await screen.findByLabelText('Compare'), '1');
    await userEvent.selectOptions(screen.getByLabelText('Second branch'), '2');
    await userEvent.click(screen.getByRole('button', { name: 'Compare branches' }));
    const table = await screen.findByRole('table', { name: 'Branch comparison' });
    expect(within(table).getByRole('row', { name: /Average progress/ })).toHaveTextContent('60');
  });
});
