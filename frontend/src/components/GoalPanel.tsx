import { useState } from 'react';
import { Check, Circle, Plus, Target, Trash2 } from 'lucide-react';
import type { Goal, GoalMilestone } from '../types/models';

interface GoalPanelProps {
  goals: Goal[];
  onAdd: (title: string) => Promise<boolean>;
  onProgress: (id: string, progress: number) => void;
  onDelete: (id: string) => void;
  onLoadMilestones: (goalId: string) => Promise<GoalMilestone[]>;
  onAddMilestone: (goalId: string, title: string) => Promise<GoalMilestone | null>;
  onToggleMilestone: (goalId: string, milestoneId: string) => Promise<GoalMilestone | null>;
  onDeleteMilestone: (goalId: string, milestoneId: string) => Promise<boolean>;
}

export function GoalPanel({
  goals,
  onAdd,
  onProgress,
  onDelete,
  onLoadMilestones,
  onAddMilestone,
  onToggleMilestone,
  onDeleteMilestone,
}: GoalPanelProps) {
  const [title, setTitle] = useState('');
  const [expandedGoalId, setExpandedGoalId] = useState<string | null>(null);
  const [milestonesByGoal, setMilestonesByGoal] = useState<Record<string, GoalMilestone[]>>({});
  const [newMilestoneTitle, setNewMilestoneTitle] = useState('');

  async function handleAdd() {
    if (!title.trim()) return;
    const ok = await onAdd(title.trim());
    if (ok) {
      setTitle('');
    }
  }

  async function toggleExpand(goalId: string) {
    if (expandedGoalId === goalId) {
      setExpandedGoalId(null);
      return;
    }
    setExpandedGoalId(goalId);
    const items = await onLoadMilestones(goalId);
    setMilestonesByGoal((prev) => ({ ...prev, [goalId]: items }));
  }

  async function handleAddMilestone(goalId: string) {
    if (!newMilestoneTitle.trim()) return;
    const created = await onAddMilestone(goalId, newMilestoneTitle.trim());
    if (created) {
      setMilestonesByGoal((prev) => ({
        ...prev,
        [goalId]: [...(prev[goalId] || []), created],
      }));
      setNewMilestoneTitle('');
    }
  }

  async function handleToggleMilestone(goalId: string, milestoneId: string) {
    const updated = await onToggleMilestone(goalId, milestoneId);
    if (updated) {
      setMilestonesByGoal((prev) => ({
        ...prev,
        [goalId]: (prev[goalId] || []).map((m) => (m.id === milestoneId ? updated : m)),
      }));
    }
  }

  async function handleDeleteMilestone(goalId: string, milestoneId: string) {
    const ok = await onDeleteMilestone(goalId, milestoneId);
    if (ok) {
      setMilestonesByGoal((prev) => ({
        ...prev,
        [goalId]: (prev[goalId] || []).filter((m) => m.id !== milestoneId),
      }));
    }
  }

  return (
    <article className="panel">
      <Target />
      <div className="panel-body">
        <label>GOAL TRACKER</label>
        <h3>What are you working towards?</h3>
        <div className="add">
          <input
            aria-label="New goal title"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleAdd()}
            placeholder="Add a goal"
          />
          <button type="button" aria-label="Add goal" onClick={handleAdd}>
            <Plus size={18} />
          </button>
        </div>
        {goals.length === 0 && <p>No goals yet.</p>}
        {goals.map((goal) => {
          const isOpen = expandedGoalId === goal.id;
          const items = milestonesByGoal[goal.id] || [];
          return (
            <div className="goal-item" key={goal.id}>
              <div className="goal-row">
                <span>
                  {goal.title} · {goal.progressPercent}% ({goal.status})
                </span>
                <div className="btn-row">
                  <button
                    type="button"
                    className="mini-btn ghost"
                    onClick={() => toggleExpand(goal.id)}
                  >
                    {isOpen ? 'Hide' : 'Milestones'}
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label={`Delete ${goal.title}`}
                    onClick={() => onDelete(goal.id)}
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              </div>
              <input
                type="range"
                aria-label={`Progress for ${goal.title}`}
                min={0}
                max={100}
                step={5}
                value={goal.progressPercent}
                onChange={(e) => onProgress(goal.id, Number(e.target.value))}
              />
              {isOpen && (
                <div className="milestone-box">
                  <div className="add compact">
                    <input
                      aria-label={`New milestone for ${goal.title}`}
                      placeholder="Add milestone"
                      value={newMilestoneTitle}
                      onChange={(e) => setNewMilestoneTitle(e.target.value)}
                      onKeyDown={(e) => e.key === 'Enter' && handleAddMilestone(goal.id)}
                    />
                    <button
                      type="button"
                      aria-label="Add milestone"
                      onClick={() => handleAddMilestone(goal.id)}
                    >
                      <Plus size={14} />
                    </button>
                  </div>
                  {items.map((ms) => (
                    <div className="milestone-row" key={ms.id}>
                      <button
                        type="button"
                        className="tick"
                        aria-label={`Toggle milestone ${ms.title}`}
                        onClick={() => handleToggleMilestone(goal.id, ms.id)}
                      >
                        {ms.completed ? <Check size={14} /> : <Circle size={14} />}
                      </button>
                      <span className={ms.completed ? 'strike' : ''}>{ms.title}</span>
                      <button
                        type="button"
                        className="icon-btn"
                        aria-label={`Delete milestone ${ms.title}`}
                        onClick={() => handleDeleteMilestone(goal.id, ms.id)}
                      >
                        <Trash2 size={12} />
                      </button>
                    </div>
                  ))}
                  {items.length === 0 && <small className="muted">No milestones yet.</small>}
                </div>
              )}
            </div>
          );
        })}
      </div>
    </article>
  );
}
