import { Activity, AlertTriangle, Check, Target } from 'lucide-react';
import type { Task } from '../types/models';
import { isTaskOverdue } from '../utils/validation';

interface MetricsBarProps {
  tasks: Task[];
}

export function MetricsBar({ tasks }: MetricsBarProps) {
  const done = tasks.filter((task) => task.status === 'DONE').length;
  const overdue = tasks.filter((task) => isTaskOverdue(task.dueDate, task.status)).length;
  const score = Math.round((done / Math.max(1, tasks.length)) * 100);

  return (
    <section className="metrics">
      <article>
        <Target />
        <small>Open tasks</small>
        <strong>{tasks.length - done}</strong>
      </article>
      <article>
        <Check />
        <small>Completed</small>
        <strong>{done}</strong>
      </article>
      <article>
        <AlertTriangle />
        <small>Overdue</small>
        <strong>{overdue}</strong>
      </article>
      <article>
        <Activity />
        <small>Progress indicator</small>
        <strong>
          {score}
          <sub>/100</sub>
        </strong>
      </article>
    </section>
  );
}
