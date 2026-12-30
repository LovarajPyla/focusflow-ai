import { useState } from 'react';
import { Check, Circle, Plus, Trash2 } from 'lucide-react';
import type { CreateTaskInput, Priority, Task } from '../types/models';

interface TaskPanelProps {
  tasks: Task[];
  onAdd: (input: CreateTaskInput) => Promise<boolean>;
  onToggle: (task: Task) => void;
  onDelete: (id: string) => void;
}

export function TaskPanel({ tasks, onAdd, onToggle, onDelete }: TaskPanelProps) {
  const [title, setTitle] = useState('');
  const [priority, setPriority] = useState<Priority>('MEDIUM');
  const [estimatedMinutes, setEstimatedMinutes] = useState(25);
  const [dueDate, setDueDate] = useState('');

  const remaining = tasks.filter((task) => task.status !== 'DONE').length;

  async function handleAdd() {
    if (!title.trim()) return;
    const ok = await onAdd({
      title: title.trim(),
      priority,
      estimatedMinutes: Math.max(1, Math.min(1440, estimatedMinutes || 25)),
      dueDate: dueDate || null,
    });
    if (ok) {
      setTitle('');
      setDueDate('');
      setEstimatedMinutes(25);
      setPriority('MEDIUM');
    }
  }

  return (
    <article className="panel">
      <div className="heading">
        <div>
          <label>EXECUTION</label>
          <h2>Tasks &amp; priorities</h2>
        </div>
        <span>{remaining} remaining</span>
      </div>

      <div className="add">
        <input
          aria-label="New task title"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          onKeyDown={(e) => e.key === 'Enter' && handleAdd()}
          placeholder="What needs to get done?"
        />
        <button type="button" aria-label="Add task" onClick={handleAdd}>
          <Plus size={18} />
        </button>
      </div>

      <div className="task-meta-inputs">
        <select
          aria-label="Task priority"
          value={priority}
          onChange={(e) => setPriority(e.target.value as Priority)}
        >
          <option value="LOW">Low</option>
          <option value="MEDIUM">Medium</option>
          <option value="HIGH">High</option>
          <option value="CRITICAL">Critical</option>
        </select>
        <input
          aria-label="Estimated minutes"
          type="number"
          min={1}
          max={1440}
          value={estimatedMinutes}
          onChange={(e) => setEstimatedMinutes(Number(e.target.value))}
          title="Estimated minutes"
        />
        <input
          aria-label="Due date"
          type="date"
          value={dueDate}
          onChange={(e) => setDueDate(e.target.value)}
        />
      </div>

      {tasks.length === 0 && <p className="muted">No tasks yet. Add one above to get started.</p>}

      {tasks.map((task) => (
        <div className="task" key={task.id}>
          <button
            type="button"
            className="tick"
            aria-label={task.status === 'DONE' ? `Mark ${task.title} incomplete` : `Mark ${task.title} complete`}
            onClick={() => onToggle(task)}
          >
            {task.status === 'DONE' ? <Check size={18} /> : <Circle size={18} />}
          </button>
          <div>
            <b className={task.status === 'DONE' ? 'strike' : ''}>{task.title}</b>
            <small>
              {task.priority} · {task.estimatedMinutes} min
              {task.dueDate ? ` · Due ${task.dueDate}` : ''}
            </small>
          </div>
          <span className={`tag ${task.priority.toLowerCase()}`}>
            {task.status === 'DONE' ? 'DONE' : task.priority}
          </span>
          <button
            type="button"
            className="icon-btn"
            aria-label={`Delete ${task.title}`}
            onClick={() => onDelete(task.id)}
          >
            <Trash2 size={15} />
          </button>
        </div>
      ))}
    </article>
  );
}
