import { useState } from 'react';
import { ArrowRight, Bot, ShieldCheck } from 'lucide-react';
import type { PlanResponse } from '../types/models';

interface PlanningPanelProps {
  plan: PlanResponse | null;
  busy: boolean;
  onBuild: (minutes: number, userGoal: string) => void;
  onDismiss: () => void;
}

export function PlanningPanel({ plan, busy, onBuild, onDismiss }: PlanningPanelProps) {
  const [minutes, setMinutes] = useState(60);
  const [userGoal, setUserGoal] = useState('');

  return (
    <article className="panel agent">
      <div className="agent-head">
        <span className="bot">
          <Bot />
        </span>
        <div>
          <label>PLANNING AGENT</label>
          <h2>Short on time?</h2>
        </div>
      </div>
      <p>Tell your agent how much time you have. It proposes a plan for your review.</p>

      <label htmlFor="plan-minutes">AVAILABLE TIME (MINUTES)</label>
      <input
        id="plan-minutes"
        className="minutes"
        type="number"
        min={1}
        max={1440}
        value={minutes}
        onChange={(e) => setMinutes(Number(e.target.value))}
      />

      <label htmlFor="plan-goal">FOCUS GOAL (OPTIONAL)</label>
      <input
        id="plan-goal"
        className="minutes"
        type="text"
        maxLength={500}
        placeholder="e.g. Finish high-priority work before lunch"
        value={userGoal}
        onChange={(e) => setUserGoal(e.target.value)}
      />

      <button
        type="button"
        className="cta"
        disabled={busy}
        onClick={() => onBuild(minutes, userGoal)}
      >
        {busy ? 'Preparing plan…' : 'Prepare my plan'} <ArrowRight size={18} />
      </button>

      {plan && (
        <div className="proposal">
          <b>
            <ShieldCheck size={16} /> Proposed plan · {plan.provider}
          </b>
          {plan.summary && <p>{plan.summary}</p>}
          {plan.suggestions.map((item, index) => (
            <p key={`${item.task_index}-${index}`}>
              {item.title} · {item.minutes} min
            </p>
          ))}
          {plan.warnings.map((warning, index) => (
            <p className="warn" key={`${warning}-${index}`}>
              {warning}
            </p>
          ))}
          <button type="button" onClick={onDismiss}>
            Dismiss proposal
          </button>
        </div>
      )}
    </article>
  );
}
