import type {
  AlertItem,
  Approval,
  ApprovalAuditEvent,
  ApprovalStatus,
  AuthConfig,
  AuthResponse,
  CreateApprovalInput,
  CreateTaskInput,
  Goal,
  GoalMilestone,
  PlanResponse,
  Task,
  TaskStatus,
  UserProfile,
} from '../types/models';
import { HttpClient } from './httpClient';

export function createFocusFlowApi(client: HttpClient) {
  return {
    auth: {
      config: () => client.request<AuthConfig>('/auth/config', { method: 'GET' }, false),
      me: () => client.request<UserProfile>('/auth/me'),
      updateTimezone: (timezone: string) =>
        client.request<UserProfile>('/auth/me/timezone', {
          method: 'PATCH',
          body: JSON.stringify({ timezone }),
        }),
      requestEmailVerification: () =>
        client.request<string>('/auth/verify-email/request', { method: 'POST' }),
      confirmEmailVerification: (otp: string) =>
        client.request<UserProfile>('/auth/verify-email/confirm', {
          method: 'POST',
          body: JSON.stringify({ otp }),
        }),
      login: (username: string, password: string) =>
        client.request<AuthResponse>(
          '/auth/login',
          { method: 'POST', body: JSON.stringify({ username, password }) },
          false,
        ),
      refresh: () => client.request<AuthResponse>('/auth/refresh', { method: 'POST' }, false),
      logout: () => client.request<void>('/auth/logout', { method: 'POST' }, false),
      exchangeOAuthCode: (code: string) =>
        client.request<AuthResponse>(
          '/auth/oauth/exchange',
          { method: 'POST', body: JSON.stringify({ code }) },
          false,
        ),
      register: (username: string, email: string, password: string, confirmPassword: string) =>
        client.request<string>(
          '/auth/register',
          { method: 'POST', body: JSON.stringify({ username, email, password, confirmPassword }) },
          false,
        ),
      forgotPassword: (email: string) =>
        client.request<string>(
          '/auth/forgot-password',
          { method: 'POST', body: JSON.stringify({ email }) },
          false,
        ),
      resetPassword: (email: string, otp: string, newPassword: string, confirmPassword: string) =>
        client.request<string>(
          '/auth/reset-password',
          { method: 'POST', body: JSON.stringify({ email, otp, newPassword, confirmPassword }) },
          false,
        ),
    },
    tasks: {
      list: () => client.request<Task[]>('/tasks'),
      create: (input: CreateTaskInput) =>
        client.request<Task>('/tasks', { method: 'POST', body: JSON.stringify(input) }),
      update: (id: string, input: CreateTaskInput) =>
        client.request<Task>(`/tasks/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
      updateStatus: (id: string, status: TaskStatus) =>
        client.request<Task>(`/tasks/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),
      remove: (id: string) => client.request<void>(`/tasks/${id}`, { method: 'DELETE' }),
    },
    goals: {
      list: () => client.request<Goal[]>('/goals'),
      create: (title: string) =>
        client.request<Goal>('/goals', { method: 'POST', body: JSON.stringify({ title }) }),
      updateProgress: (id: string, progressPercent: number) =>
        client.request<Goal>(`/goals/${id}/progress`, {
          method: 'PATCH',
          body: JSON.stringify({ progressPercent }),
        }),
      remove: (id: string) => client.request<void>(`/goals/${id}`, { method: 'DELETE' }),
      listMilestones: (goalId: string) =>
        client.request<GoalMilestone[]>(`/goals/${goalId}/milestones`),
      addMilestone: (goalId: string, title: string) =>
        client.request<GoalMilestone>(`/goals/${goalId}/milestones`, {
          method: 'POST',
          body: JSON.stringify({ title }),
        }),
      toggleMilestone: (goalId: string, milestoneId: string) =>
        client.request<GoalMilestone>(`/goals/${goalId}/milestones/${milestoneId}/toggle`, {
          method: 'PATCH',
        }),
      removeMilestone: (goalId: string, milestoneId: string) =>
        client.request<void>(`/goals/${goalId}/milestones/${milestoneId}`, { method: 'DELETE' }),
    },
    approvals: {
      list: () => client.request<Approval[]>('/approvals'),
      propose: (input: CreateApprovalInput) =>
        client.request<Approval>('/approvals', { method: 'POST', body: JSON.stringify(input) }),
      decide: (id: string, decision: Extract<ApprovalStatus, 'APPROVED' | 'REJECTED'>) =>
        client.request<Approval>(`/approvals/${id}/decision`, {
          method: 'POST',
          body: JSON.stringify({ decision }),
        }),
      cancel: (id: string) =>
        client.request<Approval>(`/approvals/${id}/cancel`, { method: 'POST' }),
      audit: (id: string) =>
        client.request<ApprovalAuditEvent[]>(`/approvals/${id}/audit`),
    },
    notifications: {
      list: () => client.request<AlertItem[]>('/notifications'),
      dismiss: (id: string) =>
        client.request<AlertItem>(`/notifications/${id}/dismiss`, { method: 'PATCH' }),
    },
    planning: {
      createPlan: (availableMinutes: number, userGoal?: string) =>
        client.request<PlanResponse>('/planning/plan', {
          method: 'POST',
          body: JSON.stringify({ availableMinutes, userGoal: userGoal?.trim() || undefined }),
        }),
    },
  };
}

export type FocusFlowApi = ReturnType<typeof createFocusFlowApi>;
