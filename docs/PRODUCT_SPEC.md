# FocusFlow AI product specification

## Vision
A personal AI chief-of-staff that helps users decide what matters, protects time, spots deadline risk early and prepares delegated work while keeping the user in control.

## Core capabilities
- Goals with measurable outcomes, target dates, milestones and priorities.
- AI-assisted goal decomposition and time-boxed daily planning.
- Deadline Guardian that compares remaining estimated effort with available capacity and warns before deadlines become critical.
- Focus sessions and activity tracking.
- Transparent productivity indicators based on goal progress, completed commitments and focus time; never a black-box judgement of a person.
- Delegation: prepare email drafts, social posts, video metadata and other work for review.

## Human approval lifecycle
DRAFT -> PENDING_APPROVAL -> APPROVED -> EXECUTING -> SUCCEEDED or FAILED. Other terminal states: REJECTED, EXPIRED, CANCELLED. Sending, publishing, deleting, purchasing or externally communicating always requires explicit authenticated approval. Any edit to content or destination invalidates the approval. Approval is single-use, time-limited and audited.

## Identity and security
Verified email, secure password hashing, short-lived access tokens, rotating refresh tokens, resource ownership checks on every endpoint, OAuth 2.0 authorization code flow with PKCE where supported, encrypted integration tokens, scoped access, revocation, rate limits and account export/deletion.

## Deadline risk model
A first explainable heuristic: remaining effort divided by available working capacity before the deadline. Include user availability, buffers and task dependencies. Risk bands are configurable; do not claim predictive accuracy until validated. Notify early and avoid alert fatigue.

## Roadmap
1. Foundation: tasks, dashboard, planning service.
2. Identity: registration, verification, login, JWT and ownership.
3. Goals: milestones, schedule and availability.
4. Agents: planning, deadline risk, productivity insights and notifications.
5. Approval center: previews, authenticated approval and audit history.
6. Integrations: email and video/social providers through scoped OAuth.
7. Reliability: tests, observability and production hardening.
