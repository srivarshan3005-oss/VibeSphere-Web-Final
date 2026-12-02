import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { fail, me, mockApi, ok, renderApp } from './test/helpers';
import type { Dashboard, EntryDetail, EntryDto, SpaceDetail, SpaceSummary } from './lib/humanity/hmApi';

beforeEach(() => {
  localStorage.clear();
});

const dash: Dashboard = { spaces: 1, myEntries: 3, openProposalsInMySpaces: 2 };
const signedIn = { 'GET /users/me': () => ok(me), 'GET /stories': () => ok([]), 'GET /hm/dashboard': () => ok(dash) };

function space(over: Partial<SpaceSummary> = {}): SpaceSummary {
  return { id: 4, title: 'Clean energy', description: 'Ideas for cities', topic: 'energy', visibility: 'PUBLIC', ownerId: 9, myAccess: 'MEMBER', createdAt: '2026-01-01T00:00:00Z', updatedAt: '2026-01-02T00:00:00Z', ...over };
}
function spaceDetail(access: SpaceSummary['myAccess'] = 'MEMBER'): SpaceDetail {
  return { space: space({ myAccess: access }), members: [], openProposals: 1 };
}
function entry(over: Partial<EntryDto> = {}): EntryDto {
  return { id: 11, spaceId: 4, authorId: 2, kind: 'IDEA', title: 'Solar roofs', body: 'Put panels on roofs', status: 'OPEN', hidden: false, aiGenerated: false, createdAt: '2026-01-03T00:00:00Z', votes: { score: 3, up: 3, down: 0, myVote: 0 }, sourceCount: 0, ...over };
}
function entryDetail(over: Partial<EntryDto> = {}): EntryDetail {
  return { entry: entry(over), comments: [{ id: 21, entryId: 11, authorId: 2, body: 'Agree', hidden: false, createdAt: '2026-01-04T00:00:00Z' }], sources: [] };
}

describe('Humanity Mind list', () => {
  it('shows the empty state and summary', async () => {
    mockApi({ ...signedIn, 'GET /hm/spaces': () => ok([]) });
    renderApp('/humanity');
    expect(await screen.findByText('No spaces yet')).toBeInTheDocument();
    expect(screen.getByLabelText('Your Humanity Mind summary')).toHaveTextContent('2 open proposals');
  });

  it('lists spaces and links to them', async () => {
    mockApi({ ...signedIn, 'GET /hm/spaces': () => ok([space()]) });
    renderApp('/humanity');
    expect(await screen.findByRole('link', { name: /Clean energy/ })).toHaveAttribute('href', '/humanity/4');
  });

  it('shows an error with retry when loading fails', async () => {
    mockApi({ ...signedIn, 'GET /hm/spaces': () => fail(500, 'boom') });
    renderApp('/humanity');
    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /try again/i })).toBeInTheDocument();
  });

  it('validates the space title and does not call the API', async () => {
    const calls = mockApi({ ...signedIn, 'GET /hm/spaces': () => ok([]) });
    renderApp('/humanity');
    await userEvent.click(await screen.findByRole('button', { name: 'Create the first space' }));
    const dialog = await screen.findByRole('dialog');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Create space' }));
    expect(await within(dialog).findByText('Give the space a title.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });

  it('searches after two characters and lists results', async () => {
    mockApi({
      ...signedIn,
      'GET /hm/spaces': () => ok([]),
      'GET /hm/search': () => ok({ spaces: [space()], entries: [entry()] }),
    });
    renderApp('/humanity');
    await userEvent.type(await screen.findByLabelText('Search spaces and entries'), 'solar');
    await userEvent.click(screen.getByRole('button', { name: 'Search' }));
    const results = await screen.findByLabelText('Search results');
    expect(within(results).getByRole('link', { name: /Idea: Solar roofs/ })).toHaveAttribute('href', '/humanity/entries/11');
  });
});

describe('Humanity Mind space page', () => {
  const spaceRoutes = (access: SpaceSummary['myAccess'], entries: EntryDto[] = [entry()]) => ({
    ...signedIn,
    'GET /hm/spaces/4': () => ok(spaceDetail(access)),
    'GET /hm/spaces/4/entries': () => ok(entries),
  });

  it('members can vote and the call reaches the API', async () => {
    const calls = mockApi({ ...spaceRoutes('MEMBER'), 'PUT /hm/entries/11/vote': () => ok({ score: 4, up: 4, down: 0, myVote: 1 }) });
    renderApp('/humanity/4');
    await userEvent.click(await screen.findByRole('button', { name: 'Upvote Solar roofs' }));
    await waitFor(() => expect(calls.find(c => c.method === 'PUT')?.data).toEqual({ value: 1 }));
  });

  it('does not offer voting on discussions', async () => {
    mockApi(spaceRoutes('MEMBER', [entry({ kind: 'DISCUSSION', title: 'Chat' })]));
    renderApp('/humanity/4');
    expect(await screen.findByText('Chat')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Upvote/ })).not.toBeInTheDocument();
  });

  it('ordinary members get no hide or member-management controls; moderators get Hide', async () => {
    mockApi(spaceRoutes('MEMBER'));
    const first = renderApp('/humanity/4');
    expect(await screen.findByText('Solar roofs')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Hide' })).not.toBeInTheDocument();
    expect(screen.queryByRole('form', { name: 'Add member' })).not.toBeInTheDocument();
    first.unmount();
    mockApi(spaceRoutes('MODERATOR'));
    renderApp('/humanity/4');
    expect(await screen.findByRole('button', { name: 'Hide' })).toBeInTheDocument();
    expect(screen.queryByRole('form', { name: 'Add member' })).not.toBeInTheDocument();
  });

  it('owner sees the member form', async () => {
    mockApi(spaceRoutes('OWNER'));
    renderApp('/humanity/4');
    expect(await screen.findByRole('form', { name: 'Add member' })).toBeInTheDocument();
  });

  it('validates a new entry and posts a valid one', async () => {
    const calls = mockApi({ ...spaceRoutes('MEMBER'), 'POST /hm/spaces/4/entries': () => ok(entry({ id: 12 }), 201) });
    renderApp('/humanity/4');
    const form = await screen.findByRole('form', { name: 'New entry' });
    await userEvent.click(within(form).getByRole('button', { name: 'Post' }));
    expect(await within(form).findByText('Give it a title.')).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
    await userEvent.type(within(form).getByLabelText('Title'), 'Bike lanes');
    await userEvent.type(within(form).getByLabelText('Details'), 'Protected lanes');
    await userEvent.click(within(form).getByRole('button', { name: 'Post' }));
    await waitFor(() => expect(calls.find(c => c.method === 'POST')?.data).toMatchObject({ kind: 'IDEA', title: 'Bike lanes' }));
  });

  it('labels the built-in summary as generated and shows only listed entries', async () => {
    mockApi({
      ...spaceRoutes('MEMBER'),
      'GET /hm/spaces/4/summary': () => ok({ generated: true, provider: 'built-in-extractive', note: 'Contains no new claims.', totalEntries: 1, byKind: { IDEA: 1 }, topEntries: ['Solar roofs (score 3)'], openProposals: [] }),
    });
    renderApp('/humanity/4');
    await userEvent.click(await screen.findByRole('button', { name: 'Generate summary' }));
    const region = await screen.findByRole('region', { name: 'Generated summary' });
    expect(region).toHaveTextContent('Generated content');
    expect(region).toHaveTextContent('Solar roofs (score 3)');
  });

  it('shows a not-found error for a hidden space', async () => {
    mockApi({ ...signedIn, 'GET /hm/spaces/4': () => fail(404, 'Space not found'), 'GET /hm/spaces/4/entries': () => fail(404, 'Space not found') });
    renderApp('/humanity/4');
    expect(await screen.findByRole('alert')).toHaveTextContent(/not found/i);
  });
});

describe('Humanity Mind entry page', () => {
  const entryRoutes = (access: SpaceSummary['myAccess'], over: Partial<EntryDto> = {}) => ({
    ...signedIn,
    'GET /hm/entries/11': () => ok(entryDetail(over)),
    'GET /hm/spaces/4': () => ok(spaceDetail(access)),
  });

  it('shows the entry, comments and the source note', async () => {
    mockApi(entryRoutes('MEMBER'));
    renderApp('/humanity/entries/11');
    expect(await screen.findByRole('heading', { name: 'Solar roofs' })).toBeInTheDocument();
    expect(screen.getByText('Agree')).toBeInTheDocument();
    expect(screen.getByText(/Nothing is generated/)).toBeInTheDocument();
  });

  it('flags AI-generated entries as unverified', async () => {
    mockApi(entryRoutes('MEMBER', { aiGenerated: true }));
    renderApp('/humanity/entries/11');
    expect(await screen.findByText(/generated by an AI tool and has not been verified/)).toBeInTheDocument();
  });

  it('lets a reader report someone else’s entry', async () => {
    const calls = mockApi({ ...entryRoutes('MEMBER'), 'POST /hm/entries/11/report': () => ok({ id: 1, status: 'OPEN' }, 201) });
    renderApp('/humanity/entries/11');
    const report = (await screen.findAllByRole('button', { name: 'Report' }))[0];
    await userEvent.click(report);
    expect(await screen.findByText(/A moderator will review this/)).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST' && c.url === '/hm/entries/11/report')).toBe(true);
  });

  it('only moderators see accept and reject on proposals', async () => {
    mockApi(entryRoutes('MEMBER', { kind: 'PROPOSAL' }));
    const first = renderApp('/humanity/entries/11');
    expect(await screen.findByRole('heading', { name: 'Solar roofs' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Accept' })).not.toBeInTheDocument();
    first.unmount();
    mockApi(entryRoutes('MODERATOR', { kind: 'PROPOSAL' }));
    renderApp('/humanity/entries/11');
    expect(await screen.findByRole('button', { name: 'Accept' })).toBeInTheDocument();
  });

  it('rejects a non-https source link without calling the API', async () => {
    const calls = mockApi(entryRoutes('MODERATOR'));
    renderApp('/humanity/entries/11');
    const form = await screen.findByRole('form', { name: 'Add source' });
    await userEvent.type(within(form).getByLabelText('Source name'), 'Paper');
    await userEvent.type(within(form).getByLabelText('Source link'), 'http://example.org');
    await userEvent.click(within(form).getByRole('button', { name: 'Add source' }));
    expect(await within(form).findByText(/must start with https/)).toBeInTheDocument();
    expect(calls.some(c => c.method === 'POST')).toBe(false);
  });
});
