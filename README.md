# FocusFlow AI

FocusFlow AI is an agent-assisted productivity workspace. Users define goals, manage tasks, receive proactive deadline alerts and request help from planning agents. External actions are designed around explicit human approval.

## Current architecture

- **Frontend:** React 19, TypeScript and Vite.
- **Core API:** Java 21, Spring Boot, Spring Security and JWT.
- **Database:** PostgreSQL.
- **Agent service:** Python, FastAPI and optional Gemini planning.
- **Local infrastructure:** Docker Compose.
- **CI:** GitHub Actions builds the backend and frontend.

## Implemented in this repository

- Email/password registration flow, email verification and short-lived JWT access tokens.
- BCrypt password hashing.
- Authenticated task endpoints with per-user task ownership.
- Goal creation and progress tracking.
- Deadline Guardian scheduled every 30 minutes. It creates per-user alerts for tasks overdue or due within two days.
- Planning endpoint with an optional Gemini provider and deterministic fallback.
- Approval request inbox with authenticated approve/reject decisions and expiry metadata.
- Responsive dashboard for tasks, goals, planning proposals, deadline alerts and approval requests.

## Important current limitations

This is an active development foundation, not a production-complete agent platform. The following are not yet implemented:
- Refresh-token rotation, password reset, account recovery, MFA and hardened session/device management.
- Calendar availability sync and a capacity-aware predictive deadline model.
- Persistent focus sessions and a validated productivity score.
- Full multi-agent orchestration and long-running agent memory.
- Gmail, YouTube and social publishing OAuth integrations and external action executors.
- Approval-to-execution workers, signed payload snapshots and immutable audit-event storage.
- Automated integration tests, migrations, rate limiting, observability and deployment hardening.

Approving an approval request currently changes its approval state only. It does not send an email, publish a video or execute any external action. Do not interpret an approval record as a connected integration.

## Run locally

1. Install Docker Desktop.
2. Copy .env.example to .env.
3. Set a unique APP_JWT_SECRET of at least 32 characters.
4. Configure SMTP values and set APP_MAIL_ENABLED=true to enable account registration and verification email.
5. Optionally set GEMINI_API_KEY to enable model-assisted planning. Without it, planning uses deterministic rules.
6. Run docker compose up --build.

Open:
- Frontend: http://localhost:5173
- Backend health: http://localhost:8080/api/actuator/health
- AI service health: http://localhost:8000/health

## API outline

- POST /api/auth/register
- POST /api/auth/verify?token=...
- POST /api/auth/login
- GET and POST /api/tasks
- PATCH /api/tasks/{id}/status
- GET and POST /api/goals
- PATCH /api/goals/{id}/progress
- GET and POST /api/approvals
- POST /api/approvals/{id}/decision
- GET /api/notifications
- POST http://localhost:8000/plan

Protected endpoints require an Authorization: Bearer access-token header.

## Security principles

- Agents may draft and recommend, but must not self-approve external actions.
- Approval must be tied to the exact content, destination and account that will be used.
- External actions must be single-use, time-limited and auditable.
- Provider tokens must remain server-side, encrypted and scoped to the minimum permissions.
- Configure HTTPS, secrets management, database backups, rate limits, security tests and a full audit trail before production.
- Never commit .env, API keys, passwords or OAuth tokens.
