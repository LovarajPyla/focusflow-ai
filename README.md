# FocusFlow AI

FocusFlow AI is an agent-assisted productivity workspace built with clean, modular vertical slices and SOLID boundaries. Users manage goals and tasks, receive proactive deadline alerts, request time-boxed plans through an authenticated AI planning proxy, and review explicit human approval requests.

## Architecture

- **Frontend (`frontend/`):** React 19, TypeScript, Vite, and Vitest. Organized into typed models, a reusable `HttpClient`, feature API modules, hooks (`useAuth`, `useWorkspace`), and focused UI panels.
- **Core API (`backend/`):** Java 21, Spring Boot 3.4, Spring Security (JWT + optional Google OAuth2), Spring Data JPA, PostgreSQL. Structured into independent packages (`common`, `config`, `auth`, `task`, `goal`, `approval`, `notification`, `planning`) communicating via narrow interfaces (`TaskSummaryPort`, `PlanningPort`, `TokenIssuer`, `AuthEmailSender`, `AuthRateLimiter`).
- **Agent service (`ai-service/`):** Python 3.12, FastAPI, Pydantic v2, and optional Gemini planning. Split into `config.py`, `schemas.py`, `security.py`, `planner.py` (`PlannerProvider` protocol with `RulesPlanner`, `GeminiPlanner`, and `PlanningOrchestrator`), and `main.py` app factory.
- **Database:** PostgreSQL 16 (H2 for automated backend tests).
- **CI:** GitHub Actions verifies all three services (`backend`, `ai-service`, `frontend`).

## Implemented features

- Username/password auth with BCrypt (72 UTF-8 byte enforcement), 5-strike 24-hour lockout (resets after expiry), rate limiting, and `tokenVersion`-backed JWT revocation.
- Email OTP password recovery with uniform non-enumerating responses, 10-minute expiry, and 5-attempt cap.
- Optional Google OAuth 2.0 / OIDC login (enabled only when `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` are set; refuses auto-linking onto unverified local accounts).
- Full task CRUD (title, priority, due date, estimate, toggle status, delete) with per-user ownership checks.
- Goal tracking with progress slider (auto-completes at 100% and reopens below 100%) and delete.
- Authenticated AI planning proxy (`POST /api/planning/plan`) forwarding the user's tasks to `ai-service` with optional `X-Service-Token` authentication, JSON-fence stripping, task-index deduplication, and deterministic rules fallback.
- Approval center with SHA-256 payload integrity hash, optimistic locking (`@Version`), propose/approve/reject/cancel endpoints, and persisted `EXPIRED` transitions.
- Deadline Guardian scheduled every 30 minutes using targeted due-date queries (`TaskSummaryPort`), DB uniqueness constraints, and dismissible alerts.

## Current limitations

- Approving a request updates its database state only; it does not send emails, publish videos, or call external APIs yet.
- Refresh-token rotation, MFA, calendar sync, focus sessions, Flyway migrations, and immutable audit-event storage are not yet implemented.
- Rate limiting is currently in-memory per backend instance (swap `AuthRateLimiter` with Redis for multi-replica deployments).

## Run locally

1. Copy `.env.example` to `.env` and fill in `APP_JWT_SECRET` (at least 32 characters) and optional `AI_SERVICE_TOKEN`, `GEMINI_API_KEY`, SMTP, or Google OAuth credentials.
2. Run `docker compose up --build`.

Open:
- Frontend: `http://localhost:5173`
- Backend health: `http://localhost:8080/api/actuator/health`
- AI service health: `http://localhost:8000/health`

## API overview

- `GET /api/auth/config`
- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/forgot-password`
- `POST /api/auth/reset-password`
- `GET / POST / PUT /{id} / PATCH /{id}/status / DELETE /{id}` on `/api/tasks`
- `GET / POST / PATCH /{id}/progress / DELETE /{id}` on `/api/goals`
- `GET / POST / POST /{id}/decision / POST /{id}/cancel` on `/api/approvals`
- `GET /api/notifications`, `PATCH /api/notifications/{id}/dismiss`
- `POST /api/planning/plan`

Protected endpoints require `Authorization: Bearer <accessToken>`.

## Run tests

- **Backend:** `cd backend && mvn -B test`
- **AI service:** `cd ai-service && pytest -v`
- **Frontend:** `cd frontend && npm test && npm run build`
