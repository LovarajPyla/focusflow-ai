import { useState } from 'react';
import { Check, Circle, Pencil, Plus, Trash2 } from 'lucide-react';
import type { CreateTaskInput, Priority, Task, TaskStatus } from '../types/models';

interface TaskPanelProps {
  tasks: Task[];
  onAdd: (input: CreateTaskInput) => Promise<boolean>;
  onUpdate: (id: string, input: CreateTaskInput) => Promise<boolean>;
  onStatusChange: (id: string, status: TaskStatus) => void;
  onToggle: (task: Task) => void;
  onDelete: (id: string) => void;
}

export function TaskPanel({ tasks, onAdd, onUpdate, onStatusChange, onToggle, onDelete }: TaskPanelProps) {
  const [title, setTitle] = useState('');
  const [priority, setPriority] = useState<Priority>('MEDIUM');
  const [estimatedMinutes, setEstimatedMinutes] = useState(25);
  const [dueDate, setDueDate] = useState('');

  const [editingId, setEditingId] = useState<string | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editPriority, setEditPriority] = useState<Priority>('MEDIUM');
  const [editMinutes, setEditMinutes] = useState(25);
  const [editDueDate, setEditDueDate] = useState('');
  const [editStatus, setEditStatus] = useState<TaskStatus>('TODO');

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

  function startEdit(task: Task) {
    setEditingId(task.id);
    setEditTitle(task.title);
    setEditPriority(task.priority);
    setEditMinutes(task.estimatedMinutes);
    setEditDueDate(task.dueDate || '');
    setEditStatus(task.status);
  }

  async function saveEdit(task: Task) {
    if (!editTitle.trim()) return;
    const ok = await onUpdate(task.id, {
      title: editTitle.trim(),
      priority: editPriority,
      estimatedMinutes: Math.max(1, Math.min(1440, editMinutes || 25)),
      dueDate: editDueDate || null,
    });
    if (ok) {
      if (editStatus !== task.status) {
        onStatusChange(task.id, editStatus);
      }
      setEditingId(null);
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

      {tasks.map((task) =>
        editingId === task.id ? (
          <div className="task-edit" key={task.id}>
            <input
              aria-label="Edit task title"
              value={editTitle}
              onChange={(e) => setEditTitle(e.target.value)}
            />
            <div className="task-edit-grid">
              <select
                aria-label="Edit priority"
                value={editPriority}
                onChange={(e) => setEditPriority(e.target.value as Priority)}
              >
                <option value="LOW">Low</option>
                <option value="MEDIUM">Medium</option>
                <option value="HIGH">High</option>
                <option value="CRITICAL">Critical</option>
              </select>
              <select
                aria-label="Edit status"
                value={editStatus}
                onChange={(e) => setEditStatus(e.target.value as TaskStatus)}
              >
                <option value="TODO">To do</option>
                <option value="IN_PROGRESS">In progress</option>
                <option value="BLOCKED">Blocked</option>
                <option value="DONE">Done</option>
              </select>
              <input
                aria-label="Edit estimated minutes"
                type="number"
                min={1}
                max={1440}
                value={editMinutes}
                onChange={(e) => setEditMinutes(Number(e.target.value))}
              />
              <input
                aria-label="Edit due date"
                type="date"
                value={editDueDate}
                onChange={(e) => setEditDueDate(e.target.value)}
              />
            </div>
            <div className="btn-row">
              <button type="button" className="mini-btn" onClick={() => saveEdit(task)}>
                Save
              </button>
              <button type="button" className="mini-btn ghost" onClick={() => setEditingId(null)}>
                Cancel
              </button>
            </div>
          </div>
        ) : (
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
                {task.status.replace('_', ' ')} · {task.priority} · {task.estimatedMinutes} min
                {task.dueDate ? ` · Due ${task.dueDate}` : ''}
              </small>
            </div>
            <span className={`tag ${task.priority.toLowerCase()}`}>
              {task.status === 'DONE' ? 'DONE' : task.priority}
            </span>
            <button
              type="button"
              className="icon-btn"
              aria-label={`Edit ${task.title}`}
              onClick={() => startEdit(task)}
            >
              <Pencil size={14} />
            </button>
            <button
              type="button"
              className="icon-btn"
              aria-label={`Delete ${task.title}`}
              onClick={() => onDelete(task.id)}
            >
              <Trash2 size={15} />
            </button>
          </div>
        ),
      )}
    </article>
  );
}
