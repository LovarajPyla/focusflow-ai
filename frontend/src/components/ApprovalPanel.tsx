import { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import type { Approval, ApprovalAuditEvent, ApprovalStatus, CreateApprovalInput } from '../types/models';

interface ApprovalPanelProps {
  approvals: Approval[];
  onPropose: (input: CreateApprovalInput) => Promise<boolean>;
  onDecide: (id: string, decision: Extract<ApprovalStatus, 'APPROVED' | 'REJECTED'>) => void;
  onCancel: (id: string) => void;
  onLoadAudit: (id: string) => Promise<ApprovalAuditEvent[]>;
}

export function ApprovalPanel({
  approvals,
  onPropose,
  onDecide,
  onCancel,
  onLoadAudit,
}: ApprovalPanelProps) {
  const [showForm, setShowForm] = useState(false);
  const [view, setView] = useState<'pending' | 'history'>('pending');
  const [actionType, setActionType] = useState('EMAIL_SEND');
  const [title, setTitle] = useState('');
  const [payloadPreview, setPayloadPreview] = useState('');
  const [auditOpenId, setAuditOpenId] = useState<string | null>(null);
  const [auditById, setAuditById] = useState<Record<string, ApprovalAuditEvent[]>>({});

  const pending = approvals.filter((item) => item.status === 'PENDING_APPROVAL');
  const history = approvals.filter((item) => item.status !== 'PENDING_APPROVAL');
  const visible = view === 'pending' ? pending : history;

  async function handleSubmit() {
    if (!title.trim() || !payloadPreview.trim()) return;
    const ok = await onPropose({
      actionType: actionType.trim(),
      title: title.trim(),
      payloadPreview: payloadPreview.trim(),
    });
    if (ok) {
      setTitle('');
      setPayloadPreview('');
      setShowForm(false);
      setView('pending');
    }
  }

  async function toggleAudit(id: string) {
    if (auditOpenId === id) {
      setAuditOpenId(null);
      return;
    }
    setAuditOpenId(id);
    const events = await onLoadAudit(id);
    setAuditById((prev) => ({ ...prev, [id]: events }));
  }

  return (
    <article className="panel">
      <ShieldCheck />
      <div className="panel-body">
        <div className="panel-inline-head">
          <div>
            <label>APPROVAL CENTER</label>
            <h3>Actions waiting for you</h3>
          </div>
          <div className="btn-row">
            <button
              type="button"
              className={`mini-btn ${view === 'history' ? 'active' : 'ghost'}`}
              onClick={() => setView(view === 'pending' ? 'history' : 'pending')}
            >
              {view === 'pending' ? `History (${history.length})` : `Pending (${pending.length})`}
            </button>
            <button type="button" className="mini-btn" onClick={() => setShowForm((v) => !v)}>
              {showForm ? 'Close' : 'New'}
            </button>
          </div>
        </div>

        {showForm && (
          <div className="proposal form-stack">
            <input
              aria-label="Action type"
              placeholder="Action type (e.g. EMAIL_SEND)"
              value={actionType}
              onChange={(e) => setActionType(e.target.value)}
            />
            <input
              aria-label="Approval title"
              placeholder="Summary title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
            <textarea
              aria-label="Payload preview"
              placeholder="Exact draft to review"
              rows={2}
              value={payloadPreview}
              onChange={(e) => setPayloadPreview(e.target.value)}
            />
            <button type="button" onClick={handleSubmit}>
              Submit for approval
            </button>
          </div>
        )}

        {visible.map((item) => {
          const isAuditOpen = auditOpenId === item.id;
          const events = auditById[item.id] || [];
          return (
            <div className="proposal" key={item.id}>
              <div className="goal-row">
                <b>{item.title}</b>
                <span className="tag">{item.status.replace('_', ' ')}</span>
              </div>
              <p>{item.actionType}</p>
              <p>{item.payloadPreview}</p>
              {item.payloadHash && (
                <p className="hash-note">SHA-256: {item.payloadHash.slice(0, 12)}…</p>
              )}
              <div className="btn-row">
                {item.status === 'PENDING_APPROVAL' && (
                  <>
                    <button type="button" onClick={() => onDecide(item.id, 'APPROVED')}>
                      Approve
                    </button>
                    <button type="button" onClick={() => onDecide(item.id, 'REJECTED')}>
                      Reject
                    </button>
                    <button type="button" onClick={() => onCancel(item.id)}>
                      Cancel
                    </button>
                  </>
                )}
                <button type="button" className="mini-btn ghost" onClick={() => toggleAudit(item.id)}>
                  {isAuditOpen ? 'Hide audit' : 'Audit trail'}
                </button>
              </div>
              {isAuditOpen && (
                <div className="audit-list">
                  {events.map((ev) => (
                    <div key={ev.id} className="audit-row">
                      <span>{ev.eventType}</span>
                      <small>{ev.createdAt.slice(0, 19).replace('T', ' ')}Z</small>
                    </div>
                  ))}
                  {events.length === 0 && <small className="muted">No audit events recorded.</small>}
                </div>
              )}
            </div>
          );
        })}
        {visible.length === 0 && (
          <p>{view === 'pending' ? 'No pending approvals.' : 'No past approval decisions yet.'}</p>
        )}
      </div>
    </article>
  );
}
