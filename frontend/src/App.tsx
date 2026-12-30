import { useCallback, useMemo, useRef, useState } from 'react';
import { LogOut, Sparkles } from 'lucide-react';
import { createFocusFlowApi } from './api/focusflowApi';
import { HttpClient } from './api/httpClient';
import { AccountBar } from './components/AccountBar';
import { AlertsPanel } from './components/AlertsPanel';
import { ApprovalPanel } from './components/ApprovalPanel';
import { AuthView } from './components/AuthView';
import { GoalPanel } from './components/GoalPanel';
import { MetricsBar } from './components/MetricsBar';
import { PlanningPanel } from './components/PlanningPanel';
import { TaskPanel } from './components/TaskPanel';
import { useAuth } from './hooks/useAuth';
import { useWorkspace } from './hooks/useWorkspace';

const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';

export default function App() {
  const [token, setTokenState] = useState('');
  const tokenRef = useRef(token);
  tokenRef.current = token;

  const [sessionNotice, setSessionNotice] = useState('');

  const setToken = useCallback((next: string) => {
    tokenRef.current = next;
    setTokenState(next);
    if (next) {
      setSessionNotice('');
    }
  }, []);

  const api = useMemo(() => {
    const refreshClient = new HttpClient({
      baseUrl: API_URL,
      getToken: () => '',
    });
    const refreshApi = createFocusFlowApi(refreshClient);

    const client = new HttpClient({
      baseUrl: API_URL,
      getToken: () => tokenRef.current,
      refreshAccessToken: async () => {
        try {
          const refreshed = await refreshApi.auth.refresh();
          if (refreshed.accessToken) {
            tokenRef.current = refreshed.accessToken;
            setTokenState(refreshed.accessToken);
            return refreshed.accessToken;
          }
          return null;
        } catch {
          return null;
        }
      },
      onUnauthorized: () => {
        tokenRef.current = '';
        setTokenState('');
        setSessionNotice('Your session expired. Please sign in again.');
      },
    });
    return createFocusFlowApi(client);
  }, []);

  const auth = useAuth(api, token, setToken);
  const workspace = useWorkspace(api, token);

  const handleSignOut = useCallback(async () => {
    try {
      await api.auth.logout();
    } catch {
      // Clear local state even if backend logout fails.
    }
    setToken('');
    workspace.reset();
    auth.setAuthMessage('');
  }, [api, auth, setToken, workspace]);

  if (auth.bootstrapping && !token) {
    return (
      <main className="auth-shell">
        <section className="auth-card">
          <p className="muted">Checking session…</p>
        </section>
      </main>
    );
  }

  if (!token) {
    return (
      <AuthView
        apiUrl={API_URL}
        authMode={auth.authMode}
        switchMode={auth.switchMode}
        username={auth.username}
        setUsername={auth.setUsername}
        email={auth.email}
        setEmail={auth.setEmail}
        password={auth.password}
        setPassword={auth.setPassword}
        confirmPassword={auth.confirmPassword}
        setConfirmPassword={auth.setConfirmPassword}
        otp={auth.otp}
        setOtp={auth.setOtp}
        authMessage={auth.authMessage || sessionNotice}
        authBusy={auth.authBusy}
        googleEnabled={auth.googleEnabled}
        onSubmit={auth.submit}
      />
    );
  }

  return (
    <main className="wrap">
      <header>
        <div className="brand">
          <span className="logo">
            <Sparkles />
          </span>
          <div>
            <b>FocusFlow AI</b>
            <small>Personal productivity command center</small>
          </div>
        </div>
        <button type="button" className="link-button" onClick={handleSignOut}>
          <LogOut size={16} /> Sign out
        </button>
      </header>

      <AccountBar
        profile={workspace.profile}
        onUpdateTimezone={workspace.updateTimezone}
        onRequestVerify={workspace.requestEmailVerification}
        onConfirmVerify={workspace.confirmEmailVerification}
      />

      {workspace.errorMessage && (
        <div className="error-banner" role="alert">
          <span>{workspace.errorMessage}</span>
          <button type="button" onClick={() => workspace.setErrorMessage('')}>
            Dismiss
          </button>
        </div>
      )}

      <section className="hero">
        <div>
          <label>YOUR GOALS. YOUR TIME. YOUR AGENTS.</label>
          <h1>
            Make room for
            <br />
            <em>what matters.</em>
          </h1>
          <p>Set meaningful goals. Stay ahead of deadlines. Delegate the busywork — without giving up control.</p>
        </div>
        <div className="hero-card">
          <Sparkles />
          <small>WORKSPACE</small>
          <b>{workspace.statusMessage}</b>
          <span>Agents prepare. You approve.</span>
        </div>
      </section>

      <MetricsBar tasks={workspace.tasks} />

      <section className="grid">
        <TaskPanel
          tasks={workspace.tasks}
          goals={workspace.goals}
          onAdd={workspace.addTask}
          onUpdate={workspace.updateTask}
          onStatusChange={workspace.setTaskStatus}
          onToggle={workspace.toggleTaskStatus}
          onDelete={workspace.deleteTask}
        />
        <PlanningPanel
          plan={workspace.plan}
          busy={workspace.planningBusy}
          onBuild={workspace.buildPlan}
          onDismiss={() => workspace.setPlan(null)}
        />
      </section>

      <section className="grid lower">
        <GoalPanel
          goals={workspace.goals}
          onAdd={workspace.addGoal}
          onProgress={workspace.updateGoalProgress}
          onDelete={workspace.deleteGoal}
          onLoadMilestones={workspace.loadMilestones}
          onAddMilestone={workspace.addMilestone}
          onToggleMilestone={workspace.toggleMilestone}
          onDeleteMilestone={workspace.deleteMilestone}
        />
        <ApprovalPanel
          approvals={workspace.approvals}
          onPropose={workspace.proposeApproval}
          onDecide={workspace.decideApproval}
          onCancel={workspace.cancelApproval}
          onLoadAudit={workspace.loadApprovalAudit}
        />
        <AlertsPanel alerts={workspace.alerts} onDismiss={workspace.dismissAlert} />
      </section>

      <footer>
        <span>FOCUSFLOW AI</span>
        <span>Agents suggest · You decide · External actions require approval</span>
      </footer>
    </main>
  );
}