import { useCallback, useEffect, useState } from 'react';
import type { FocusFlowApi } from '../api/focusflowApi';
import type {
  AlertItem,
  Approval,
  ApprovalStatus,
  CreateApprovalInput,
  CreateTaskInput,
  Goal,
  PlanResponse,
  Task,
  TaskStatus,
  UserProfile,
} from '../types/models';

export function useWorkspace(api: FocusFlowApi, token: string) {
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [goals, setGoals] = useState<Goal[]>([]);
  const [approvals, setApprovals] = useState<Approval[]>([]);
  const [alerts, setAlerts] = useState<AlertItem[]>([]);
  const [plan, setPlan] = useState<PlanResponse | null>(null);
  const [statusMessage, setStatusMessage] = useState('Sign in to load your private workspace');
  const [errorMessage, setErrorMessage] = useState('');
  const [planningBusy, setPlanningBusy] = useState(false);

  const reset = useCallback(() => {
    setProfile(null);
    setTasks([]);
    setGoals([]);
    setApprovals([]);
    setAlerts([]);
    setPlan(null);
    setErrorMessage('');
    setStatusMessage('Sign in to load your private workspace');
  }, []);

  const reportError = useCallback((error: unknown, fallback: string) => {
    setErrorMessage(error instanceof Error ? error.message : fallback);
  }, []);

  const load = useCallback(async () => {
    setErrorMessage('');
    const [loadedProfile, loadedTasks, loadedGoals, loadedApprovals, loadedAlerts] = await Promise.all([
      api.auth.me(),
      api.tasks.list(),
      api.goals.list(),
      api.approvals.list(),
      api.notifications.list(),
    ]);
    setProfile(loadedProfile);
    setTasks(loadedTasks);
    setGoals(loadedGoals);
    setApprovals(loadedApprovals);
    setAlerts(loadedAlerts);
    setStatusMessage('Connected · your private workspace');
  }, [api]);

  useEffect(() => {
    if (!token) {
      reset();
      return;
    }
    load().catch((error) => {
      reportError(error, 'Could not load workspace. Please sign in again.');
      setStatusMessage('Workspace unavailable');
    });
  }, [load, reportError, reset, token]);

  const addTask = useCallback(
    async (input: CreateTaskInput): Promise<boolean> => {
      try {
        setErrorMessage('');
        const saved = await api.tasks.create(input);
        setTasks((prev) => [saved, ...prev]);
        return true;
      } catch (error) {
        reportError(error, 'Could not create task.');
        return false;
      }
    },
    [api, reportError],
  );

  const updateTask = useCallback(
    async (id: string, input: CreateTaskInput): Promise<boolean> => {
      try {
        setErrorMessage('');
        const updated = await api.tasks.update(id, input);
        setTasks((prev) => prev.map((item) => (item.id === id ? updated : item)));
        return true;
      } catch (error) {
        reportError(error, 'Could not update task.');
        return false;
      }
    },
    [api, reportError],
  );

  const setTaskStatus = useCallback(
    async (id: string, nextStatus: TaskStatus) => {
      try {
        setErrorMessage('');
        const updated = await api.tasks.updateStatus(id, nextStatus);
        setTasks((prev) => prev.map((item) => (item.id === id ? updated : item)));
      } catch (error) {
        reportError(error, 'Could not update task status.');
      }
    },
    [api, reportError],
  );

  const toggleTaskStatus = useCallback(
    async (task: Task) => {
      await setTaskStatus(task.id, task.status === 'DONE' ? 'TODO' : 'DONE');
    },
    [setTaskStatus],
  );

  const deleteTask = useCallback(
    async (id: string) => {
      try {
        setErrorMessage('');
        await api.tasks.remove(id);
        setTasks((prev) => prev.filter((item) => item.id !== id));
      } catch (error) {
        reportError(error, 'Could not delete task.');
      }
    },
    [api, reportError],
  );

  const addGoal = useCallback(
    async (title: string): Promise<boolean> => {
      try {
        setErrorMessage('');
        const saved = await api.goals.create(title);
        setGoals((prev) => [saved, ...prev]);
        return true;
      } catch (error) {
        reportError(error, 'Could not create goal.');
        return false;
      }
    },
    [api, reportError],
  );

  const updateGoalProgress = useCallback(
    async (id: string, progressPercent: number) => {
      try {
        setErrorMessage('');
        const updated = await api.goals.updateProgress(id, progressPercent);
        setGoals((prev) => prev.map((item) => (item.id === id ? updated : item)));
      } catch (error) {
        reportError(error, 'Could not update goal progress.');
      }
    },
    [api, reportError],
  );

  const deleteGoal = useCallback(
    async (id: string) => {
      try {
        setErrorMessage('');
        await api.goals.remove(id);
        setGoals((prev) => prev.filter((item) => item.id !== id));
      } catch (error) {
        reportError(error, 'Could not delete goal.');
      }
    },
    [api, reportError],
  );

  const proposeApproval = useCallback(
    async (input: CreateApprovalInput): Promise<boolean> => {
      try {
        setErrorMessage('');
        const created = await api.approvals.propose(input);
        setApprovals((prev) => [created, ...prev]);
        return true;
      } catch (error) {
        reportError(error, 'Could not create approval request.');
        return false;
      }
    },
    [api, reportError],
  );

  const decideApproval = useCallback(
    async (id: string, decision: Extract<ApprovalStatus, 'APPROVED' | 'REJECTED'>) => {
      try {
        setErrorMessage('');
        const updated = await api.approvals.decide(id, decision);
        setApprovals((prev) => prev.map((item) => (item.id === id ? updated : item)));
      } catch (error) {
        reportError(error, 'Could not submit approval decision.');
        api.approvals.list().then(setApprovals).catch(() => {});
      }
    },
    [api, reportError],
  );

  const cancelApproval = useCallback(
    async (id: string) => {
      try {
        setErrorMessage('');
        const updated = await api.approvals.cancel(id);
        setApprovals((prev) => prev.map((item) => (item.id === id ? updated : item)));
      } catch (error) {
        reportError(error, 'Could not cancel approval request.');
      }
    },
    [api, reportError],
  );

  const dismissAlert = useCallback(
    async (id: string) => {
      try {
        setErrorMessage('');
        await api.notifications.dismiss(id);
        setAlerts((prev) => prev.filter((item) => item.id !== id));
      } catch (error) {
        reportError(error, 'Could not dismiss alert.');
      }
    },
    [api, reportError],
  );

  const buildPlan = useCallback(
    async (availableMinutes: number, userGoal: string) => {
      if (availableMinutes < 1 || availableMinutes > 1440) {
        setErrorMessage('Available time must be between 1 and 1440 minutes.');
        return;
      }
      setPlanningBusy(true);
      try {
        setErrorMessage('');
        const result = await api.planning.createPlan(availableMinutes, userGoal);
        setPlan(result);
      } catch (error) {
        setPlan({
          summary: 'Could not prepare a plan.',
          warnings: [error instanceof Error ? error.message : 'Agent service unavailable.'],
          suggestions: [],
          requires_approval: true,
          provider: 'unavailable',
        });
      } finally {
        setPlanningBusy(false);
      }
    },
    [api],
  );

  const updateTimezone = useCallback(
    async (timezone: string) => {
      try {
        setErrorMessage('');
        const updated = await api.auth.updateTimezone(timezone);
        setProfile(updated);
      } catch (error) {
        reportError(error, 'Could not update timezone.');
      }
    },
    [api, reportError],
  );

  const requestEmailVerification = useCallback(async (): Promise<string | null> => {
    try {
      setErrorMessage('');
      return await api.auth.requestEmailVerification();
    } catch (error) {
      reportError(error, 'Could not send verification email.');
      return null;
    }
  }, [api, reportError]);

  const confirmEmailVerification = useCallback(
    async (otp: string): Promise<boolean> => {
      try {
        setErrorMessage('');
        const updated = await api.auth.confirmEmailVerification(otp);
        setProfile(updated);
        return true;
      } catch (error) {
        reportError(error, 'Could not verify email.');
        return false;
      }
    },
    [api, reportError],
  );

  const loadMilestones = useCallback(
    async (goalId: string) => {
      try {
        return await api.goals.listMilestones(goalId);
      } catch (error) {
        reportError(error, 'Could not load milestones.');
        return [];
      }
    },
    [api, reportError],
  );

  const addMilestone = useCallback(
    async (goalId: string, title: string) => {
      try {
        setErrorMessage('');
        return await api.goals.addMilestone(goalId, title);
      } catch (error) {
        reportError(error, 'Could not add milestone.');
        return null;
      }
    },
    [api, reportError],
  );

  const toggleMilestone = useCallback(
    async (goalId: string, milestoneId: string) => {
      try {
        setErrorMessage('');
        return await api.goals.toggleMilestone(goalId, milestoneId);
      } catch (error) {
        reportError(error, 'Could not update milestone.');
        return null;
      }
    },
    [api, reportError],
  );

  const deleteMilestone = useCallback(
    async (goalId: string, milestoneId: string): Promise<boolean> => {
      try {
        setErrorMessage('');
        await api.goals.removeMilestone(goalId, milestoneId);
        return true;
      } catch (error) {
        reportError(error, 'Could not delete milestone.');
        return false;
      }
    },
    [api, reportError],
  );

  const loadApprovalAudit = useCallback(
    async (id: string) => {
      try {
        return await api.approvals.audit(id);
      } catch (error) {
        reportError(error, 'Could not load approval audit trail.');
        return [];
      }
    },
    [api, reportError],
  );

  return {
    profile,
    tasks,
    goals,
    approvals,
    alerts,
    plan,
    setPlan,
    statusMessage,
    errorMessage,
    setErrorMessage,
    planningBusy,
    reset,
    updateTimezone,
    requestEmailVerification,
    confirmEmailVerification,
    addTask,
    updateTask,
    setTaskStatus,
    toggleTaskStatus,
    deleteTask,
    addGoal,
    updateGoalProgress,
    deleteGoal,
    loadMilestones,
    addMilestone,
    toggleMilestone,
    deleteMilestone,
    proposeApproval,
    decideApproval,
    cancelApproval,
    loadApprovalAudit,
    dismissAlert,
    buildPlan,
  };
}
