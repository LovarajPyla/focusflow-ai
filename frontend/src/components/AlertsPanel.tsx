import { AlertTriangle, X } from 'lucide-react';
import type { AlertItem } from '../types/models';

interface AlertsPanelProps {
  alerts: AlertItem[];
  onDismiss: (id: string) => void;
}

export function AlertsPanel({ alerts, onDismiss }: AlertsPanelProps) {
  return (
    <article className="panel">
      <AlertTriangle />
      <div className="panel-body">
        <label>DEADLINE GUARDIAN</label>
        <h3>Proactive alerts</h3>
        {alerts.slice(0, 5).map((alert) => (
          <div className="alert-row" key={alert.id}>
            <p className="warn">
              {alert.severity}: {alert.title}
            </p>
            <button
              type="button"
              className="icon-btn"
              aria-label={`Dismiss alert ${alert.title}`}
              onClick={() => onDismiss(alert.id)}
            >
              <X size={14} />
            </button>
          </div>
        ))}
        {alerts.length === 0 && <p>No deadline alerts right now.</p>}
      </div>
    </article>
  );
}
