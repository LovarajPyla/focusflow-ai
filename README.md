# FocusFlow AI

An AI-assisted productivity workspace for tasks, focus sessions, activity journaling and evidence-based daily planning.

## Product scope
- Account registration and login with JWT authentication.
- Task management with subject, activity type, priority and estimated Pomodoro cycles.
- Focus timer with work, short-break and long-break sessions, persisted session history and browser sound alerts.
- Daily and weekly activity summaries.
- AI planning assistant backed by a separate Python service and graph-based workflow. AI suggestions are advisory; task mutations require explicit user confirmation.
- Dark-first responsive interface.

## Architecture

```mermaid
flowchart LR
  UI[React + TypeScript] --> API[Spring Boot REST API]
  API --> DB[(PostgreSQL)]
  API --> AI[FastAPI AI service]
  AI --> LLM[Gemini API]
```

The Spring Boot service owns identity, authorization and durable business data. The AI service is stateless and receives only the context needed for a planning request. It does not access the database directly.

## Repository layout

- `frontend/` React application
- `backend/` Spring Boot API
- `ai-service/` FastAPI + LangGraph orchestration
- `infra/` local development configuration

## Quick start

1. Copy `.env.example` to `.env` and set `JWT_SECRET`. Add `GEMINI_API_KEY` to enable live AI responses.
2. Run `docker compose up --build`.
3. Frontend: http://localhost:5173, API: http://localhost:8080, AI health: http://localhost:8000/health.

Without a Gemini key, the AI service returns a safe deterministic planning response so the rest of the application remains usable.

## Development

See the README files in each service for local commands. Never commit `.env`, credentials, tokens or production secrets.

## Security notes

This repository is a development foundation, not a production security certification. Configure HTTPS, managed secrets, database backups, rate limits, email verification, refresh-token rotation and an operational monitoring policy before production deployment.
