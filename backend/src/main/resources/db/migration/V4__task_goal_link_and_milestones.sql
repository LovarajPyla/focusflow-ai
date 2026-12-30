-- Task-to-goal linking and goal milestones.

ALTER TABLE tasks ADD COLUMN IF NOT EXISTS goal_id varchar(255);
CREATE INDEX IF NOT EXISTS idx_tasks_owner_goal ON tasks (owner_id, goal_id);

CREATE TABLE IF NOT EXISTS goal_milestones (
    id varchar(255) PRIMARY KEY,
    goal_id varchar(255) NOT NULL,
    owner_id varchar(255) NOT NULL,
    title varchar(180) NOT NULL,
    completed boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_milestones_goal_created ON goal_milestones (goal_id, created_at);
