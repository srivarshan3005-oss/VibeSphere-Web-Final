import { api } from '../api';

/** Typed client for the Life Branch API (/api/life). Uses the shared `api` instance, so auth and refresh apply. */

export type Visibility = 'PRIVATE' | 'SHARED' | 'PUBLIC';
export type Access = 'NONE' | 'VIEW' | 'EDIT' | 'OWNER';
export type GoalCategory = 'CAREER' | 'HEALTH' | 'LEARNING' | 'FINANCE' | 'RELATIONSHIPS' | 'CREATIVE' | 'OTHER';
export type GoalStatus = 'OPEN' | 'ACHIEVED' | 'DROPPED';
export type BranchKind = 'ACTUAL' | 'ALTERNATIVE' | 'FUTURE';

export type JourneySummary = {
  id: number;
  title: string;
  description: string | null;
  visibility: Visibility;
  status: 'ACTIVE' | 'ARCHIVED';
  ownerId: number;
  myAccess: Access;
  createdAt: string;
  updatedAt: string;
};
export type BranchDto = { id: number; parentId: number | null; kind: BranchKind; title: string; description: string | null };
export type GoalDto = { id: number; branchId: number | null; category: GoalCategory; title: string; description: string | null; status: GoalStatus; progress: number; targetDate: string | null };
export type MilestoneDto = { id: number; goalId: number | null; branchId: number | null; title: string; dueDate: string | null; completed: boolean };
export type DecisionDto = { id: number; branchId: number | null; title: string; context: string | null; chosenOption: string | null; decidedOn: string | null };
export type HabitDto = { id: number; title: string; cadence: 'DAILY' | 'WEEKLY'; currentStreak: number; checkinsLast30Days: number };
export type ReflectionDto = { id: number; authorId: number; kind: 'REFLECTION' | 'JOURNAL'; body: string; attachmentUrl: string | null; sharedWithMembers: boolean; createdAt: string };
export type MemberDto = { userId: number; role: 'VIEWER' | 'EDITOR' };
export type JourneyDetail = {
  journey: JourneySummary;
  overallProgress: number;
  branches: BranchDto[];
  goals: GoalDto[];
  milestones: MilestoneDto[];
  decisions: DecisionDto[];
  habits: HabitDto[];
  reflections: ReflectionDto[];
  members: MemberDto[];
};
export type TimelineEvent = { type: string; id: number; title: string; date: string };
export type BranchStats = { branchId: number; title: string; kind: BranchKind; goals: number; goalsAchieved: number; averageProgress: number; milestones: number; milestonesCompleted: number; decisions: number };
export type BranchComparison = { a: BranchStats; b: BranchStats };
export type Dashboard = { journeys: number; openGoals: number; achievedGoals: number; upcomingMilestones: MilestoneDto[] };

export type JourneyInput = { title: string; description?: string; visibility?: Visibility; status?: 'ACTIVE' | 'ARCHIVED' };
export type GoalInput = { title: string; description?: string; category?: GoalCategory; status?: GoalStatus; progress?: number; targetDate?: string | null; branchId?: number | null };
export type BranchInput = { title: string; description?: string; kind?: BranchKind; parentId?: number | null };
export type MilestoneInput = { title: string; dueDate?: string | null; goalId?: number | null; branchId?: number | null; completed?: boolean };
export type DecisionInput = { title: string; context?: string; chosenOption?: string; decidedOn?: string | null; branchId?: number | null };
export type ReflectionInput = { body: string; kind?: 'REFLECTION' | 'JOURNAL'; attachmentUrl?: string; sharedWithMembers?: boolean };

export const lifeApi = {
  list: (page = 0) => api.get<JourneySummary[]>('/life/journeys', { params: { page } }).then(r => r.data),
  dashboard: () => api.get<Dashboard>('/life/dashboard').then(r => r.data),
  search: (q: string, includePublic = false) => api.get<JourneySummary[]>('/life/search', { params: { q, includePublic } }).then(r => r.data),
  create: (body: JourneyInput) => api.post<JourneySummary>('/life/journeys', body).then(r => r.data),
  get: (id: number) => api.get<JourneyDetail>(`/life/journeys/${id}`).then(r => r.data),
  update: (id: number, body: JourneyInput) => api.put<JourneySummary>(`/life/journeys/${id}`, body).then(r => r.data),
  remove: (id: number) => api.delete(`/life/journeys/${id}`).then(r => r.data),

  setMember: (id: number, username: string, role: 'VIEWER' | 'EDITOR') =>
    api.put<MemberDto>(`/life/journeys/${id}/members/${encodeURIComponent(username)}`, { role }).then(r => r.data),
  removeMember: (id: number, userId: number) => api.delete(`/life/journeys/${id}/members/${userId}`).then(r => r.data),

  addGoal: (id: number, body: GoalInput) => api.post<GoalDto>(`/life/journeys/${id}/goals`, body).then(r => r.data),
  updateGoal: (goalId: number, body: GoalInput) => api.put<GoalDto>(`/life/goals/${goalId}`, body).then(r => r.data),
  removeGoal: (goalId: number) => api.delete(`/life/goals/${goalId}`).then(r => r.data),

  addBranch: (id: number, body: BranchInput) => api.post<BranchDto>(`/life/journeys/${id}/branches`, body).then(r => r.data),
  removeBranch: (branchId: number) => api.delete(`/life/branches/${branchId}`).then(r => r.data),

  addMilestone: (id: number, body: MilestoneInput) => api.post<MilestoneDto>(`/life/journeys/${id}/milestones`, body).then(r => r.data),
  updateMilestone: (mid: number, body: MilestoneInput) => api.put<MilestoneDto>(`/life/milestones/${mid}`, body).then(r => r.data),
  removeMilestone: (mid: number) => api.delete(`/life/milestones/${mid}`).then(r => r.data),

  addDecision: (id: number, body: DecisionInput) => api.post<DecisionDto>(`/life/journeys/${id}/decisions`, body).then(r => r.data),
  removeDecision: (did: number) => api.delete(`/life/decisions/${did}`).then(r => r.data),

  addHabit: (id: number, title: string) => api.post<HabitDto>(`/life/journeys/${id}/habits`, { title, cadence: 'DAILY' }).then(r => r.data),
  removeHabit: (hid: number) => api.delete(`/life/habits/${hid}`).then(r => r.data),
  checkin: (hid: number, day?: string) => api.post<HabitDto>(`/life/habits/${hid}/checkins`, day ? { day } : {}).then(r => r.data),

  addReflection: (id: number, body: ReflectionInput) => api.post<ReflectionDto>(`/life/journeys/${id}/reflections`, body).then(r => r.data),
  removeReflection: (rid: number) => api.delete(`/life/reflections/${rid}`).then(r => r.data),

  timeline: (id: number) => api.get<TimelineEvent[]>(`/life/journeys/${id}/timeline`).then(r => r.data),
  compare: (id: number, a: number, b: number) => api.get<BranchComparison>(`/life/journeys/${id}/compare`, { params: { a, b } }).then(r => r.data),
};
