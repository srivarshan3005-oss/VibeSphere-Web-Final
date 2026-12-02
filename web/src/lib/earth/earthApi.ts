import { api } from '../api';

/** Typed client for the Mission Earth API (/api/earth). Uses the shared `api` instance, so auth and refresh apply. */

export type Visibility = 'PRIVATE' | 'SHARED' | 'PUBLIC';
export type MissionKind = 'MISSION' | 'INITIATIVE' | 'RESTORATION';
export type MissionStatus = 'DRAFT' | 'ACTIVE' | 'PAUSED' | 'COMPLETED' | 'CANCELLED';
export type Level = 'NONE' | 'READER' | 'MEMBER' | 'REVIEWER' | 'COORDINATOR' | 'OWNER';
export type ImpactStatus = 'REPORTED' | 'ESTIMATED' | 'VERIFIED';
export type ReviewDecision = 'VERIFIED' | 'REJECTED' | 'CORRECTION_REQUESTED';

export type MissionSummary = { id: number; title: string; summary: string | null; kind: MissionKind; topic: string | null; regionText: string | null; status: MissionStatus; visibility: Visibility; ownerId: number; ownerUsername: string; createdAt: string; updatedAt: string; myLevel: Level; version: number };
export type MemberDto = { userId: number; username: string; displayName: string; role: 'OWNER' | 'MEMBER' | 'COORDINATOR' | 'REVIEWER' };
export type MilestoneDto = { id: number; title: string; dueDate: string | null; status: 'PENDING' | 'DONE'; completedAt: string | null; overdue: boolean };
export type ProgressDto = { done: number; total: number; hasData: boolean; percent: number };
export type TotalLine = { category: string; unit: string; status: ImpactStatus; statusLabel: string; total: number };
export type MissionDetail = { mission: MissionSummary; members: MemberDto[]; milestones: MilestoneDto[]; progress: ProgressDto; impactTotals: TotalLine[]; integrityNote: string };
export type UpdateDto = { id: number; authorId: number; authorUsername: string; parentId: number | null; body: string; hidden: boolean; createdAt: string };
export type EvidenceDto = { id: number; label: string; url: string | null; note: string | null; collectedOn: string | null; submittedBy: number; submittedByUsername: string; createdAt: string };
export type ImpactDto = { id: number; category: string; value: number; unit: string; method: string | null; source: string | null; measuredOn: string | null; status: ImpactStatus; statusLabel: string; explanation: string; reportedBy: number; reportedByUsername: string; verifiedBy: number | null; verifiedAt: string | null; evidenceIds: number[]; createdAt: string };
export type ReviewDto = { id: number; reviewerId: number; reviewerUsername: string; decision: ReviewDecision | 'REVERTED'; note: string; createdAt: string };

export type MissionInput = { title: string; summary?: string; kind?: MissionKind; topic?: string; regionText?: string; visibility?: Visibility; version?: number };
export type EvidenceInput = { label: string; url?: string; note?: string; collectedOn?: string };
export type ImpactInput = { category: string; value: number; unit: string; method?: string; source?: string; measuredOn?: string; explanation: string; estimated: boolean; evidenceIds?: number[] };

const m = (id: number) => `/earth/missions/${id}`;

export const earthApi = {
  missions: (topic = '', q = '', page = 0) => api.get<MissionSummary[]>('/earth/missions', { params: { topic, q, page } }).then(r => r.data),
  create: (body: MissionInput) => api.post<MissionSummary>('/earth/missions', body).then(r => r.data),
  mission: (id: number) => api.get<MissionDetail>(m(id)).then(r => r.data),
  update: (id: number, body: MissionInput) => api.put<MissionSummary>(m(id), body).then(r => r.data),
  setStatus: (id: number, status: MissionStatus) => api.put<MissionSummary>(`${m(id)}/status`, { status }).then(r => r.data),
  remove: (id: number) => api.delete(m(id)).then(r => r.data),
  join: (id: number) => api.post<MemberDto>(`${m(id)}/join`).then(r => r.data),
  leave: (id: number) => api.delete(`${m(id)}/membership`).then(r => r.data),
  setMember: (id: number, username: string, role: 'MEMBER' | 'COORDINATOR' | 'REVIEWER') => api.put<MemberDto>(`${m(id)}/members/${encodeURIComponent(username)}`, { role }).then(r => r.data),
  addMilestone: (id: number, title: string, dueDate?: string) => api.post<MilestoneDto>(`${m(id)}/milestones`, { title, dueDate }).then(r => r.data),
  completeMilestone: (id: number, mid: number) => api.post<MilestoneDto>(`${m(id)}/milestones/${mid}/complete`).then(r => r.data),
  reopenMilestone: (id: number, mid: number) => api.post<MilestoneDto>(`${m(id)}/milestones/${mid}/reopen`).then(r => r.data),
  updates: (id: number, page = 0) => api.get<UpdateDto[]>(`${m(id)}/updates`, { params: { page } }).then(r => r.data),
  postUpdate: (id: number, body: string, parentId?: number) => api.post<UpdateDto>(`${m(id)}/updates`, { body, parentId }).then(r => r.data),
  hideUpdate: (id: number, uid: number) => api.post<UpdateDto>(`${m(id)}/updates/${uid}/hide`).then(r => r.data),
  unhideUpdate: (id: number, uid: number) => api.post<UpdateDto>(`${m(id)}/updates/${uid}/unhide`).then(r => r.data),
  reportUpdate: (id: number, uid: number, reason: string) => api.post(`${m(id)}/updates/${uid}/report`, { reason }).then(r => r.data),
  evidence: (id: number) => api.get<EvidenceDto[]>(`${m(id)}/evidence`).then(r => r.data),
  addEvidence: (id: number, body: EvidenceInput) => api.post<EvidenceDto>(`${m(id)}/evidence`, body).then(r => r.data),
  removeEvidence: (id: number, eid: number) => api.delete(`${m(id)}/evidence/${eid}`).then(r => r.data),
  impacts: (id: number) => api.get<ImpactDto[]>(`${m(id)}/impacts`).then(r => r.data),
  reportImpact: (id: number, body: ImpactInput) => api.post<ImpactDto>(`${m(id)}/impacts`, body).then(r => r.data),
  review: (id: number, iid: number, decision: ReviewDecision, note: string, method?: string) => api.post<ImpactDto>(`${m(id)}/impacts/${iid}/review`, { decision, note, method }).then(r => r.data),
  reviews: (id: number, iid: number) => api.get<ReviewDto[]>(`${m(id)}/impacts/${iid}/reviews`).then(r => r.data),
  reportMission: (id: number, reason: string) => api.post(`${m(id)}/report`, { reason }).then(r => r.data),
};
