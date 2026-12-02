import { api } from '../api';

/** Typed client for the Possibility Worlds API. Uses the shared `api` instance, so auth and refresh apply. */

export type Visibility = 'PRIVATE' | 'SHARED' | 'PUBLIC';
export type Access = 'NONE' | 'VIEW' | 'EDIT' | 'OWNER';
export type ItemKind = 'ASSUMPTION' | 'CONSTRAINT' | 'RISK' | 'UNCERTAINTY' | 'OPPORTUNITY';

export type WorldSummary = {
  id: number;
  title: string;
  description: string | null;
  visibility: Visibility;
  version: number;
  ownerId: number;
  ownerName: string;
  createdAt: string;
  updatedAt: string;
  myAccess: Access;
};

export type ScenarioDto = {
  id: number;
  worldId: number;
  parentId: number | null;
  name: string;
  description: string | null;
  modelJson: string;
  version: number;
  createdBy: number | null;
  createdAt: string;
  updatedAt: string;
};

export type ItemDto = {
  id: number;
  worldId: number;
  kind: ItemKind;
  title: string;
  detail: string | null;
  probability: number | null;
  impact: number | null;
  riskScore: number | null;
  createdBy: number | null;
  createdAt: string;
};

export type EvidenceDto = {
  id: number;
  worldId: number;
  itemId: number | null;
  scenarioId: number | null;
  label: string;
  sourceUrl: string | null;
  note: string | null;
  createdBy: number | null;
  createdAt: string;
};

export type MemberDto = { userId: number; username: string | null; displayName: string | null; role: 'VIEWER' | 'EDITOR' };

export type WorldDetail = {
  world: WorldSummary;
  scenarios: ScenarioDto[];
  items: ItemDto[];
  evidence: EvidenceDto[];
  members: MemberDto[];
};

export type VersionDto = { version: number; scenarioId: number | null; actorId: number | null; createdAt: string; snapshot: string };

export type WorldInput = { title: string; description?: string; visibility?: Visibility };
export type ItemInput = { kind: ItemKind; title: string; detail?: string; probability?: number; impact?: number };
export type ScenarioInput = { name: string; description?: string; parentId?: number | null; modelJson: string };
export type EvidenceInput = { label: string; sourceUrl?: string; note?: string; itemId?: number | null; scenarioId?: number | null };

export const worldsApi = {
  list: (page = 0) => api.get<WorldSummary[]>('/worlds', { params: { page } }).then(r => r.data),
  listPublic: (page = 0) => api.get<WorldSummary[]>('/worlds/public', { params: { page } }).then(r => r.data),
  create: (body: WorldInput) => api.post<WorldSummary>('/worlds', body).then(r => r.data),
  get: (id: number) => api.get<WorldDetail>(`/worlds/${id}`).then(r => r.data),
  update: (id: number, body: WorldInput) => api.put<WorldSummary>(`/worlds/${id}`, body).then(r => r.data),
  remove: (id: number) => api.delete(`/worlds/${id}`).then(r => r.data),

  addMember: (id: number, userId: number, role: 'VIEWER' | 'EDITOR') =>
    api.post<MemberDto>(`/worlds/${id}/members`, { userId, role }).then(r => r.data),
  removeMember: (id: number, userId: number) => api.delete(`/worlds/${id}/members/${userId}`).then(r => r.data),

  addItem: (id: number, body: ItemInput) => api.post<ItemDto>(`/worlds/${id}/items`, body).then(r => r.data),
  removeItem: (id: number, itemId: number) => api.delete(`/worlds/${id}/items/${itemId}`).then(r => r.data),

  createScenario: (id: number, body: ScenarioInput) => api.post<ScenarioDto>(`/worlds/${id}/scenarios`, body).then(r => r.data),
  updateScenario: (id: number, scenarioId: number, body: ScenarioInput) =>
    api.put<ScenarioDto>(`/worlds/${id}/scenarios/${scenarioId}`, body).then(r => r.data),
  removeScenario: (id: number, scenarioId: number) => api.delete(`/worlds/${id}/scenarios/${scenarioId}`).then(r => r.data),
  /** Sends repeated ?scenarioIds=1&scenarioIds=2 (the form Spring binds to a List). */
  compare: (id: number, scenarioIds: number[]) =>
    api.get<{ scenarios: ScenarioDto[]; note: string }>(`/worlds/${id}/compare`, {
      params: { scenarioIds: scenarioIds.map(String) },
      paramsSerializer: { indexes: null },
    }).then(r => r.data),

  addEvidence: (id: number, body: EvidenceInput) => api.post<EvidenceDto>(`/worlds/${id}/evidence`, body).then(r => r.data),
  removeEvidence: (id: number, evidenceId: number) => api.delete(`/worlds/${id}/evidence/${evidenceId}`).then(r => r.data),

  versions: (id: number) => api.get<VersionDto[]>(`/worlds/${id}/versions`).then(r => r.data),
};
