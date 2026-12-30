# FocusFlow AI

FocusFlow AI is an agent-assisted productivity workspace built with modular, low-coupling, high-cohesion vertical slices following SOLID principles. Users manage goals, milestones, and linked tasks, receive timezone-aware proactive deadline alerts, request time-boxed plans through an authenticated AI planning proxy, and review audited human approval requests.

## Architecture

- **Frontend (`frontend/`):** React 19, TypeScript, Vite, and Vitest. Split into typed models (`src/types`), utilities (`src/utils`), a reusable `HttpClient` with single-flight `401` token refresh (`src/api`), hooks (`useAuth`, `useWorkspace`), and focused UI panels (`AccountBar`, `AuthView`, `MetricsBar`, `TaskPanel`, `GoalPanel`, `PlanningPanel`, `ApprovalPanel`, `AlertsPanel`).
- **Core API (`backend/`):** Java 21, Spring Boot 3.4, Spring Security (JWT + rotating `HttpOnly` refresh cookies + optional Google OAuth2), Spring Data JPA, optional Redis rate limiting, Flyway, and PostgreSQL 16. Organized into independent packages (`common`, `config`, `auth`, `task`, `goal`, `approval`, `notification`, `planning`) connected through narrow interfaces (`TaskSummaryPort`, `GoalOwnershipPort`, `UserPreferencePort`, `PlanningPort`, `TokenIssuer`, `AuthEmailSender`, `AuthRateLimiter`).
- **Agent service (`ai-service/`):** Python 3.12, FastAPI, Pydantic v2, and optional Gemini planning. Split into `config.py`, `schemas.py`, `security.py`, `planner.py` (`PlannerProvider` protocol with `RulesPlanner`, `GeminiPlanner`, and `PlanningOrchestrator`), and `main.py` app factory. Kept internal to the Docker Compose network (`expose: ["8000"]`).
- **Database:** PostgreSQL 16 with versioned Flyway migrations (`V1`–`V5`) and Hibernate `ddl-auto: validate`. Automated backend tests run on H2; all five migrations and core endpoints are verified against PostgreSQL 16.
- **CI:** GitHub Actions runs tests and builds for all three services (`backend`, `ai-service`, `frontend`).

## Implemented features

- **Identity & session security:**
  - Username/password auth with BCrypt (72 UTF-8 byte enforcement), 5-strike 24-hour lockout (resets after lock expiry), and swappable rate limiting (`InMemoryAuthRateLimiter` default, atomic Lua `RedisAuthRateLimiter` via `APP_RATE_LIMIT_STORE=redis`).
  - Short-lived JWT access tokens (`15 min`) backed by `tokenVersion` revocation plus rotating `HttpOnly; SameSite=Lax` refresh cookies (`ff_refresh`, SHA-256 hashed) with **reuse-detection family revocation**.
  - Silent session restore on page reload and single-flight refresh retry on `401`.
  - Standalone email verification OTP (`GET /api/auth/me`, `POST /api/auth/verify-email/request`, `POST /api/auth/verify-email/confirm`) and email OTP password recovery (non-enumerating, 10-min TTL, 5-attempt cap, full session revocation on reset).
  - Optional Google OAuth 2.0 / OIDC login using a **60-second single-use `#oauth_code` exchange**, refusing auto-linking onto unverified local accounts to prevent pre-account takeover.
  - Per-user IANA timezone preference (`PATCH /api/auth/me/timezone`) respected by both `DeadlineGuardian` and AI planning.
- **Tasks & Goals:**
  - Full task CRUD with priority, status (`TODO`, `IN_PROGRESS`, `BLOCKED`, `DONE`), due date, estimated minutes, optional goal linking (`goalId`, ownership-verified via `GoalOwnershipPort`), inline editing, filter pills, toggle, delete, composable query filtering (`?status=&priority=&goalId=`), and pagination (`GET /api/tasks/page`).
  - Goal tracking with progress slider (auto-completes at `100%` and reopens below `100%`), delete, and expandable **milestones** (add, toggle, delete).
- **AI Planning Proxy:**
  - Authenticated `POST /api/planning/plan` loads the user's tasks via `TaskSummaryPort`, passes the user's local `today_date`, and proxies to `ai-service` with optional `X-Service-Token` verification.
  - Gemini JSON-fence stripping, `task_index` deduplication, budget enforcement, error logging, and deterministic rules fallback.
- **Approval Center:**
  - SHA-256 `payloadHash` integrity snapshot, `@Version` optimistic locking, propose/approve/reject/cancel endpoints, persisted `EXPIRED` transitions, **Pending / History** toggle, and an append-only **immutable audit log** (`GET /api/approvals/{id}/audit`).
- **Deadline Guardian:**
  - Scheduled every 30 minutes using targeted due-date queries (`TaskSummaryPort`), per-user timezone evaluation (`UserPreferencePort`), DB unique constraint on `(task_id, severity)`, replica race handling, and dismissible alerts.

## Current limitations & future roadmap

- Approving a request updates its database state and immutable audit log only; it does not send emails, publish videos, or call external APIs yet.
- Future product features: persistent focus sessions, calendar availability sync, capacity-aware predictive deadline risk model, signed external action payloads, scoped Gmail/YouTube/social OAuth executors, and multi-agent orchestration.

## Run locally

1. Copy `.env.example` to `.env`.
2. Set `APP_JWT_SECRET` (at least 32 random bytes) and optionally `AI_SERVICE_TOKEN`, `GEMINI_API_KEY`, SMTP, Google OAuth, or Redis (`APP_RATE_LIMIT_STORE=redis`) settings.
3. For local HTTP keep `APP_COOKIE_SECURE=false`; set `APP_COOKIE_SECURE=true` behind HTTPS in production.
4. Run `docker compose up --build`.

Open:
- Frontend: `http://localhost:5173`
- Backend health: `http://localhost:8080/api/actuator/health`
- `ai-service` is internal to the Compose network (`http://ai-service:8000`) and accessed via `/api/planning/plan`.

See [docs/AUTHENTICATION_SETUP.md](docs/AUTHENTICATION_SETUP.md) for Google OAuth, SMTP, email verification, and Redis rate-limit setup details.

## Flyway migrations

| Version | Description |
|---|---|
| `V1` | Baseline schema (`app_users`, `tasks`, `goals`, `approval_requests`, `deadline_alerts`) |
| `V2` | `refresh_tokens` and `oauth_login_codes` |
| `V3` | User `timezone` and standalone email verification OTP columns |
| `V4` | `tasks.goal_id` and `goal_milestones` |
| `V5` | Append-only `approval_audit_events` |

## API overview

| Group | Endpoints |
|---|---|
| **Auth & Account** | `GET /api/auth/config`, `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `POST /api/auth/oauth/exchange`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`, `GET /api/auth/me`, `PATCH /api/auth/me/timezone`, `POST /api/auth/verify-email/request`, `POST /api/auth/verify-email/confirm` |
| **Tasks** | `GET /api/tasks` (filters: `status`, `priority`, `goalId`), `GET /api/tasks/page`, `POST /api/tasks`, `PUT /api/tasks/{id}`, `PATCH /api/tasks/{id}/status`, `DELETE /api/tasks/{id}` |
| **Goals & Milestones** | `GET /api/goals`, `POST /api/goals`, `PATCH /api/goals/{id}/progress`, `DELETE /api/goals/{id}`, `GET/POST /api/goals/{id}/milestones`, `PATCH /api/goals/{id}/milestones/{milestoneId}/toggle`, `DELETE /api/goals/{id}/milestones/{milestoneId}` |
| **Approvals & Audit** | `GET /api/approvals`, `POST /api/approvals`, `POST /api/approvals/{id}/decision`, `POST /api/approvals/{id}/cancel`, `GET /api/approvals/{id}/audit` |
| **Notifications** | `GET /api/notifications`, `PATCH /api/notifications/{id}/dismiss` |
| **Planning** | `POST /api/planning/plan` |

Protected endpoints require `Authorization: Bearer <accessToken>`.

## Run tests & builds

- **Backend:** `cd backend && mvn -B test` (15 tests — unit + MockMvc integration)
- **AI service:** `cd ai-service && pytest -v` (7 tests)
- **Frontend:** `cd frontend && npm test && npm run build` (7 Vitest tests + `tsc -b` + Vite production build; `npm audit`: 0 vulnerabilities)
