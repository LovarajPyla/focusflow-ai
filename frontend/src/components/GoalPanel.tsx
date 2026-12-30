import { useState } from 'react';
import { Plus, Target, Trash2 } from 'lucide-react';
import type { Goal } from '../types/models';

interface GoalPanelProps {
  goals: Goal[];
  onAdd: (title: string) => Promise<boolean>;
  onProgress: (id: string, progress: number) => void;
  onDelete: (id: string) => void;
}

export function GoalPanel({ goals, onAdd, onProgress, onDelete }: GoalPanelProps) {
  const [title, setTitle] = useState('');

  async function handleAdd() {
    if (!title.trim()) return;
    const ok = await onAdd(title.trim());
    if (ok) {
      setTitle('');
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
        {goals.map((goal) => (
          <div className="goal-item" key={goal.id}>
            <div className="goal-row">
              <span>
                {goal.title} · {goal.progressPercent}% ({goal.status})
              </span>
              <button
                type="button"
                className="icon-btn"
                aria-label={`Delete ${goal.title}`}
                onClick={() => onDelete(goal.id)}
              >
                <Trash2 size={14} />
              </button>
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
          </div>
        ))}
      </div>
    </article>
  );
}
