-- Append-only immutable audit trail for approval lifecycle transitions.

CREATE TABLE IF NOT EXISTS approval_audit_events (
    id varchar(255) PRIMARY KEY,
    approval_id varchar(255) NOT NULL,
    owner_id varchar(255) NOT NULL,
    actor_id varchar(255) NOT NULL,
    event_type varchar(40) NOT NULL,
    status_before varchar(40),
    status_after varchar(40) NOT NULL,
    payload_hash varchar(64),
    created_at timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_approval_audit_approval_created
    ON approval_audit_events (approval_id, created_at ASC);
