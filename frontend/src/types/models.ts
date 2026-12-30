export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'DONE' | 'BLOCKED';
export type GoalStatus = 'ACTIVE' | 'PAUSED' | 'COMPLETED' | 'CANCELLED';
export type ApprovalStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED' | 'EXPIRED' | 'CANCELLED';
export type AuthMode = 'login' | 'register' | 'forgot' | 'reset';

export interface Task {
  id: string;
  title: string;
  description?: string;
  priority: Priority;
  status: TaskStatus;
  dueDate?: string | null;
  estimatedMinutes: number;
  goalId?: string | null;
  createdAt?: string;
}

export interface CreateTaskInput {
  title: string;
  description?: string;
  priority: Priority;
  dueDate?: string | null;
  estimatedMinutes: number;
  goalId?: string | null;
}

export interface GoalMilestone {
  id: string;
  goalId: string;
  title: string;
  completed: boolean;
  createdAt: string;
}

export interface Goal {
  id: string;
  title: string;
  outcome?: string;
  targetDate?: string | null;
  status: GoalStatus;
  progressPercent: number;
}

export interface Approval {
  id: string;
  title: string;
  actionType: string;
  payloadPreview: string;
  payloadHash?: string;
  status: ApprovalStatus;
  expiresAt: string;
  decidedAt?: string | null;
}

export interface CreateApprovalInput {
  actionType: string;
  title: string;
  payloadPreview: string;
}

export interface ApprovalAuditEvent {
  id: string;
  approvalId: string;
  actorId: string;
  eventType: string;
  statusBefore: ApprovalStatus | null;
  statusAfter: ApprovalStatus;
  payloadHash?: string | null;
  createdAt: string;
}

export interface AlertItem {
  id: string;
  taskId: string;
  title: string;
  severity: 'OVERDUE' | 'URGENT' | 'UPCOMING' | string;
  dismissed?: boolean;
  createdAt: string;
}

export interface PlanSuggestion {
  task_index: number;
  title: string;
  minutes: number;
}

export interface PlanResponse {
  summary: string;
  suggestions: PlanSuggestion[];
  warnings: string[];
  requires_approval: boolean;
  provider: 'rules' | 'gemini' | 'unavailable';
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

export interface AuthConfig {
  googleEnabled: boolean;
}

export interface UserProfile {
  id: string;
  username: string;
  email: string | null;
  emailVerified: boolean;
  timezone: string;
}
