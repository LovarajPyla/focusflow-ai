# FocusFlow AI

FocusFlow AI is an agent-assisted productivity workspace built with modular, low-coupling, high-cohesion vertical slices following SOLID principles. Users manage goals and tasks, receive proactive deadline alerts, request time-boxed plans through an authenticated AI planning proxy, and review human approval requests.

## Architecture

- **Frontend (`frontend/`):** React 19, TypeScript, Vite, and Vitest. Split into typed domain models (`src/types`), utilities (`src/utils`), reusable `HttpClient` with single-flight `401` token refresh (`src/api`), hooks (`useAuth`, `useWorkspace`), and focused UI panels (`src/components`).
- **Core API (`backend/`):** Java 21, Spring Boot 3.4, Spring Security (JWT + rotating `HttpOnly` refresh cookies + optional Google OAuth2), Spring Data JPA, Flyway, and PostgreSQL 16. Organized into independent packages (`common`, `config`, `auth`, `task`, `goal`, `approval`, `notification`, `planning`) connected through narrow interfaces (`TaskSummaryPort`, `PlanningPort`, `TokenIssuer`, `AuthEmailSender`, `AuthRateLimiter`).
- **Agent service (`ai-service/`):** Python 3.12, FastAPI, Pydantic v2, and optional Gemini planning. Split into `config.py`, `schemas.py`, `security.py`, `planner.py` (`PlannerProvider` protocol with `RulesPlanner`, `GeminiPlanner`, and `PlanningOrchestrator`), and `main.py` app factory. Kept internal to the Docker Compose network (`expose: ["8000"]`).
- **Database:** PostgreSQL 16 with versioned Flyway migrations (`V1__init_schema.sql`, `V2__refresh_tokens_and_oauth_codes.sql`) and Hibernate `ddl-auto: validate`. Automated backend tests run on H2; migrations and endpoints are also verified against PostgreSQL 16.
- **CI:** GitHub Actions runs tests and builds for all three services (`backend`, `ai-service`, `frontend`).

## Implemented features

- **Identity & session security:**
  - Username/password auth with BCrypt (72 UTF-8 byte enforcement), 5-strike 24-hour lockout (resets after lock expiry), and per-key rate limiting.
  - Short-lived JWT access tokens (`15 min`) backed by `tokenVersion` revocation plus rotating `HttpOnly; SameSite=Lax` refresh cookies (`ff_refresh`, hashed with SHA-256) with **reuse-detection family revocation**.
  - Silent session restore on page reload and single-flight refresh retry on `401`.
  - Email OTP password recovery with uniform non-enumerating responses, 10-minute expiry, 5-attempt cap, and full session/token revocation on reset.
  - Optional Google OAuth 2.0 / OIDC login using a **60-second single-use `#oauth_code` exchange** (never putting a JWT in the redirect URL), refusing auto-linking onto unverified local accounts to prevent pre-account takeover.
- **Tasks & Goals:**
  - Full task CRUD with priority, status (`TODO`, `IN_PROGRESS`, `BLOCKED`, `DONE`), due date, estimated minutes, inline editing, toggle, and delete.
  - Goal tracking with progress slider (auto-completes at `100%` and reopens below `100%`) and delete.
- **AI Planning Proxy:**
  - Authenticated `POST /api/planning/plan` loads the user's tasks via `TaskSummaryPort` and proxies to `ai-service` with optional `X-Service-Token` verification.
  - Gemini JSON-fence stripping, `task_index` deduplication, budget enforcement, error logging, and deterministic rules fallback.
- **Approval Center:**
  - SHA-256 `payloadHash` integrity snapshot, `@Version` optimistic locking, propose/approve/reject/cancel endpoints, persisted `EXPIRED` status transitions, and a **Pending / History** UI toggle.
- **Deadline Guardian:**
  - Scheduled every 30 minutes using targeted due-date queries (`TaskSummaryPort`), DB unique constraint on `(task_id, severity)`, replica race handling, and dismissible alerts.

## Current limitations & pending roadmap

- Approving a request updates its database state only; it does not send emails, publish videos, or call external APIs yet.
- Standalone email verification on registration (local signups remain unverified until OTP password reset).
- Distributed Redis-backed `AuthRateLimiter` for multi-replica deployments (currently in-memory per instance).
- User timezone preferences (deadline checks currently evaluate in UTC).
- Task ↔ goal linking, milestones, pagination/filtering, focus sessions, calendar sync, capacity-aware risk model, immutable audit log, and external OAuth executors.

## Run locally

1. Copy `.env.example` to `.env`.
2. Set `APP_JWT_SECRET` (at least 32 random bytes) and optionally `AI_SERVICE_TOKEN`, `GEMINI_API_KEY`, SMTP, or Google OAuth credentials.
3. For local HTTP keep `APP_COOKIE_SECURE=false`; set `APP_COOKIE_SECURE=true` behind HTTPS in production.
4. Run `docker compose up --build`.

Open:
- Frontend: `http://localhost:5173`
- Backend health: `http://localhost:8080/api/actuator/health`
- `ai-service` is internal to the Compose network (`http://ai-service:8000`) and accessed via `/api/planning/plan`.

See [docs/AUTHENTICATION_SETUP.md](docs/AUTHENTICATION_SETUP.md) for Google OAuth and SMTP setup details.

## API overview

| Group | Endpoints |
|---|---|
| **Auth** | `GET /api/auth/config`, `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `POST /api/auth/oauth/exchange`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password` |
| **Tasks** | `GET /api/tasks`, `POST /api/tasks`, `PUT /api/tasks/{id}`, `PATCH /api/tasks/{id}/status`, `DELETE /api/tasks/{id}` |
| **Goals** | `GET /api/goals`, `POST /api/goals`, `PATCH /api/goals/{id}/progress`, `DELETE /api/goals/{id}` |
| **Approvals** | `GET /api/approvals`, `POST /api/approvals`, `POST /api/approvals/{id}/decision`, `POST /api/approvals/{id}/cancel` |
| **Notifications** | `GET /api/notifications`, `PATCH /api/notifications/{id}/dismiss` |
| **Planning** | `POST /api/planning/plan` |

Protected endpoints require `Authorization: Bearer <accessToken>`.

## Run tests & builds

- **Backend:** `cd backend && mvn -B test` (12 tests — unit + MockMvc integration)
- **AI service:** `cd ai-service && pytest -v` (6 tests)
- **Frontend:** `cd frontend && npm test && npm run build` (7 Vitest tests + `tsc -b` + Vite production build; `npm audit` reports 0 vulnerabilities)
