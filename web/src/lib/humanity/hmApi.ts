import { api } from '../api';

/** Typed client for the Humanity Mind API (/api/hm). Uses the shared `api` instance, so auth and refresh apply. */

export type Visibility = 'PRIVATE' | 'SHARED' | 'PUBLIC';
export type SpaceAccess = 'NONE' | 'MEMBER' | 'MODERATOR' | 'OWNER';
export type EntryKind = 'IDEA' | 'PROPOSAL' | 'CONTRIBUTION' | 'DISCUSSION';
export type EntryStatus = 'OPEN' | 'ACCEPTED' | 'REJECTED';

export type SpaceSummary = { id: number; title: string; description: string | null; topic: string | null; visibility: Visibility; ownerId: number; myAccess: SpaceAccess; createdAt: string; updatedAt: string };
export type SpaceDetail = { space: SpaceSummary; members: { userId: number; role: 'MEMBER' | 'MODERATOR' }[]; openProposals: number };
export type Tally = { score: number; up: number; down: number; myVote: number };
export type EntryDto = { id: number; spaceId: number; authorId: number; kind: EntryKind; title: string; body: string; status: EntryStatus; hidden: boolean; aiGenerated: boolean; createdAt: string; votes: Tally; sourceCount: number };
export type CommentDto = { id: number; entryId: number; authorId: number; body: string; hidden: boolean; createdAt: string };
export type SourceDto = { id: number; label: string; url: string | null; note: string | null; addedBy: number };
export type EntryDetail = { entry: EntryDto; comments: CommentDto[]; sources: SourceDto[] };
export type GeneratedSummary = { generated: boolean; provider: string; note: string; totalEntries: number; byKind: Record<string, number>; topEntries: string[]; openProposals: string[] };
export type Dashboard = { spaces: number; myEntries: number; openProposalsInMySpaces: number };
export type SearchResult = { spaces: SpaceSummary[]; entries: EntryDto[] };

export type SpaceInput = { title: string; description?: string; topic?: string; visibility?: Visibility };
export type EntryInput = { kind: EntryKind; title: string; body: string };

export const hmApi = {
  spaces: (topic = '', page = 0) => api.get<SpaceSummary[]>('/hm/spaces', { params: { topic, page } }).then(r => r.data),
  createSpace: (body: SpaceInput) => api.post<SpaceSummary>('/hm/spaces', body).then(r => r.data),
  space: (id: number) => api.get<SpaceDetail>(`/hm/spaces/${id}`).then(r => r.data),
  removeSpace: (id: number) => api.delete(`/hm/spaces/${id}`).then(r => r.data),
  setMember: (id: number, username: string, role: 'MEMBER' | 'MODERATOR') =>
    api.put(`/hm/spaces/${id}/members/${encodeURIComponent(username)}`, { role }).then(r => r.data),
  entries: (id: number, kind = '', page = 0) => api.get<EntryDto[]>(`/hm/spaces/${id}/entries`, { params: { kind, page } }).then(r => r.data),
  createEntry: (id: number, body: EntryInput) => api.post<EntryDto>(`/hm/spaces/${id}/entries`, body).then(r => r.data),
  entry: (id: number) => api.get<EntryDetail>(`/hm/entries/${id}`).then(r => r.data),
  removeEntry: (id: number) => api.delete(`/hm/entries/${id}`).then(r => r.data),
  hide: (id: number) => api.post<EntryDto>(`/hm/entries/${id}/hide`).then(r => r.data),
  unhide: (id: number) => api.post<EntryDto>(`/hm/entries/${id}/unhide`).then(r => r.data),
  decide: (id: number, status: EntryStatus) => api.put<EntryDto>(`/hm/entries/${id}/decision`, { status }).then(r => r.data),
  vote: (id: number, value: -1 | 1) => api.put<Tally>(`/hm/entries/${id}/vote`, { value }).then(r => r.data),
  addComment: (id: number, body: string) => api.post<CommentDto>(`/hm/entries/${id}/comments`, { body }).then(r => r.data),
  removeComment: (id: number) => api.delete(`/hm/comments/${id}`).then(r => r.data),
  hideComment: (id: number) => api.post<CommentDto>(`/hm/comments/${id}/hide`).then(r => r.data),
  addSource: (id: number, body: { label: string; url?: string; note?: string }) => api.post<SourceDto>(`/hm/entries/${id}/sources`, body).then(r => r.data),
  removeSource: (id: number) => api.delete(`/hm/sources/${id}`).then(r => r.data),
  reportEntry: (id: number, reason: string, details?: string) => api.post(`/hm/entries/${id}/report`, { reason, details }).then(r => r.data),
  reportComment: (id: number, reason: string, details?: string) => api.post(`/hm/comments/${id}/report`, { reason, details }).then(r => r.data),
  summary: (id: number) => api.get<GeneratedSummary>(`/hm/spaces/${id}/summary`).then(r => r.data),
  search: (q: string) => api.get<SearchResult>('/hm/search', { params: { q } }).then(r => r.data),
  dashboard: () => api.get<Dashboard>('/hm/dashboard').then(r => r.data),
};
