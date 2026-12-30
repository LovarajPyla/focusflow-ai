-- FocusFlow AI baseline schema (PostgreSQL)
-- Written idempotently to support both fresh databases and upgrades from pre-Flyway schemas.

CREATE TABLE IF NOT EXISTS app_users (
    id varchar(255) PRIMARY KEY,
    email varchar(254) NOT NULL UNIQUE,
    password_hash varchar(255) NOT NULL,
    recovery_email varchar(254) UNIQUE,
    google_subject varchar(255) UNIQUE,
    email_verified boolean NOT NULL DEFAULT false,
    failed_login_attempts integer NOT NULL DEFAULT 0,
    token_version integer NOT NULL DEFAULT 0,
    locked_until timestamptz,
    reset_otp_hash varchar(255),
    reset_otp_expires_at timestamptz,
    reset_otp_attempts integer NOT NULL DEFAULT 0
);

ALTER TABLE app_users ADD COLUMN IF NOT EXISTS recovery_email varchar(254);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS google_subject varchar(255);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_verified boolean NOT NULL DEFAULT false;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS failed_login_attempts integer NOT NULL DEFAULT 0;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS token_version integer NOT NULL DEFAULT 0;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS locked_until timestamptz;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS reset_otp_hash varchar(255);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS reset_otp_expires_at timestamptz;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS reset_otp_attempts integer NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS tasks (
    id varchar(255) PRIMARY KEY,
    title varchar(180) NOT NULL,
    description varchar(2000),
    priority varchar(255) NOT NULL,
    status varchar(255) NOT NULL,
    due_date date,
    estimated_minutes integer,
    created_at timestamptz,
    owner_id varchar(255) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_tasks_owner_created ON tasks (owner_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_tasks_due_status ON tasks (due_date, status);

CREATE TABLE IF NOT EXISTS goals (
    id varchar(255) PRIMARY KEY,
    title varchar(180) NOT NULL,
    outcome varchar(2000),
    target_date date,
    status varchar(255) NOT NULL,
    progress_percent integer NOT NULL DEFAULT 0,
    owner_id varchar(255) NOT NULL,
    created_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_goals_owner_created ON goals (owner_id, created_at DESC);

CREATE TABLE IF NOT EXISTS approval_requests (
    id varchar(255) PRIMARY KEY,
    version bigint,
    action_type varchar(80) NOT NULL,
    title varchar(180) NOT NULL,
    payload_preview varchar(10000) NOT NULL,
    payload_hash varchar(64),
    status varchar(255) NOT NULL,
    owner_id varchar(255) NOT NULL,
    created_at timestamptz,
    expires_at timestamptz,
    decided_at timestamptz
);

ALTER TABLE approval_requests ADD COLUMN IF NOT EXISTS version bigint DEFAULT 0;
ALTER TABLE approval_requests ADD COLUMN IF NOT EXISTS payload_hash varchar(64);

CREATE INDEX IF NOT EXISTS idx_approvals_owner_created ON approval_requests (owner_id, created_at DESC);

CREATE TABLE IF NOT EXISTS deadline_alerts (
    id varchar(255) PRIMARY KEY,
    owner_id varchar(255) NOT NULL,
    task_id varchar(255) NOT NULL,
    title varchar(255) NOT NULL,
    severity varchar(32) NOT NULL,
    dismissed boolean NOT NULL DEFAULT false,
    created_at timestamptz,
    CONSTRAINT uk_deadline_alert_task_severity UNIQUE (task_id, severity)
);

ALTER TABLE deadline_alerts ADD COLUMN IF NOT EXISTS dismissed boolean NOT NULL DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_deadline_alerts_owner_active ON deadline_alerts (owner_id, dismissed, created_at DESC);
