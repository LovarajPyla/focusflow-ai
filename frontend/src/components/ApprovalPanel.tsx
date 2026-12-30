import { useState } from 'react';
import { ShieldCheck } from 'lucide-react';
import type { Approval, ApprovalStatus, CreateApprovalInput } from '../types/models';

interface ApprovalPanelProps {
  approvals: Approval[];
  onPropose: (input: CreateApprovalInput) => Promise<boolean>;
  onDecide: (id: string, decision: Extract<ApprovalStatus, 'APPROVED' | 'REJECTED'>) => void;
  onCancel: (id: string) => void;
}

export function ApprovalPanel({ approvals, onPropose, onDecide, onCancel }: ApprovalPanelProps) {
  const [showForm, setShowForm] = useState(false);
  const [actionType, setActionType] = useState('EMAIL_SEND');
  const [title, setTitle] = useState('');
  const [payloadPreview, setPayloadPreview] = useState('');

  const pending = approvals.filter((item) => item.status === 'PENDING_APPROVAL');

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
    }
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
          <button type="button" className="mini-btn" onClick={() => setShowForm((v) => !v)}>
            {showForm ? 'Close' : 'New'}
          </button>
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

        {pending.map((item) => (
          <div className="proposal" key={item.id}>
            <b>{item.title}</b>
            <p>{item.actionType}</p>
            <p>{item.payloadPreview}</p>
            <div className="btn-row">
              <button type="button" onClick={() => onDecide(item.id, 'APPROVED')}>
                Approve
              </button>
              <button type="button" onClick={() => onDecide(item.id, 'REJECTED')}>
                Reject
              </button>
              <button type="button" onClick={() => onCancel(item.id)}>
                Cancel
              </button>
            </div>
          </div>
        ))}
        {pending.length === 0 && <p>No pending approvals.</p>}
      </div>
    </article>
  );
}
