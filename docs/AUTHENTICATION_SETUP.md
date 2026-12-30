# FocusFlow AI authentication setup

The authentication flow supports username/password sign-in, account registration, rotating `HttpOnly` refresh cookies, email OTP password recovery, and optional Google OAuth 2.0 / OIDC sign-in using a single-use exchange code. Provider credentials are never stored in source control.

## 1. Google sign-in (OAuth 2.0 / OpenID Connect)

1. In Google Cloud Console, create or select a project.
2. Configure the OAuth consent screen and add your account as a test user while the app is in testing.
3. Create an OAuth client ID of type **Web application**.
4. Add this authorized redirect URI for local development:

   `http://localhost:8080/api/login/oauth2/code/google`

5. Put the client ID and client secret in your local, untracked `.env` file:

   ```dotenv
   GOOGLE_CLIENT_ID=your-google-oauth-client-id
   GOOGLE_CLIENT_SECRET=your-google-oauth-client-secret
   APP_FRONTEND_URL=http://localhost:5173
   ```

6. Restart the backend. The **Continue with Google** button appears only when both `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` are configured. When blank, the backend still starts cleanly with Google OAuth disabled.

### How Google sign-in completes safely
- Spring Security runs the OAuth authorization-code flow.
- FocusFlow accepts only Google identities with `email_verified = true`.
- To prevent pre-account takeover, FocusFlow **refuses to auto-link** a Google identity onto an existing *unverified* local account (users must prove email ownership via OTP password reset first).
- On success, the backend issues a **60-second, single-use opaque code** and redirects to `${APP_FRONTEND_URL}/#oauth_code=<code>`. No JWT is ever placed in the URL.
- The frontend exchanges that code via `POST /api/auth/oauth/exchange` to receive a short-lived access token and an `HttpOnly; SameSite=Lax` refresh cookie (`ff_refresh`).

## 2. Sessions & rotating refresh tokens

- Access tokens expire after 15 minutes (`APP_JWT_EXPIRATION_SECONDS=900`) and include a `ver` (`tokenVersion`) claim checked on every authenticated request.
- Refresh tokens are opaque random values stored as SHA-256 hashes in `refresh_tokens` (`APP_REFRESH_EXPIRATION_DAYS=7`) and sent via an `HttpOnly; SameSite=Lax; Path=/api/auth` cookie.
- On page reload, the frontend calls `POST /api/auth/refresh` to silently restore the session. On `401`, `HttpClient` performs a single-flight refresh and retries parallel requests once.
- Reusing a rotated or revoked refresh token revokes the entire session family (`family_id`) immediately.
- Calling `POST /api/auth/logout` revokes the refresh token and clears the cookie.
- Set `APP_COOKIE_SECURE=true` in production when served over HTTPS.

## 3. Email OTP password recovery

Registration requires a recovery email. Forgot-password sends a six-digit code valid for 10 minutes with a maximum of five attempts. Resetting the password updates the BCrypt hash, marks the recovery email verified, increments `tokenVersion` (immediately revoking old access tokens), and revokes all active refresh tokens.

To prevent account enumeration, `POST /api/auth/forgot-password` returns the same `200 OK` message whether the address exists or SMTP delivery fails (delivery errors are logged server-side).

Configure SMTP in your local, untracked `.env` file (for Gmail, enable 2-Step Verification and create an **App Password**):

```dotenv
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-sending-address@gmail.com
SMTP_PASSWORD=your-16-character-app-password
APP_MAIL_FROM=your-sending-address@gmail.com
```

## 4. Standalone email verification & timezone preference

- Newly registered local accounts start with `emailVerified = false` until ownership is proven (either via OTP password reset or the standalone verification flow).
- Authenticated users can call `POST /api/auth/verify-email/request` and `POST /api/auth/verify-email/confirm` (or use the **Verify email** button in the workspace account bar). Once verified, Google OAuth can safely link to the account.
- Users can set their IANA timezone via `PATCH /api/auth/me/timezone` (e.g. `Asia/Kolkata`, `America/New_York`). Both `DeadlineGuardian` and the AI planning service use this timezone to evaluate overdue deadlines.

## 5. Account, lockout & distributed rate limiting

- Usernames are case-insensitive and unique (stored in the legacy `app_users.email` column for backwards compatibility).
- Passwords require at least 8 characters and at most 72 UTF-8 bytes (enforced on both frontend and backend).
- Five failed password attempts lock the account for 24 hours; once the lock expires, the next failed attempt starts a fresh 5-attempt budget.
- Rate limits apply to `/auth/register`, `/auth/login`, `/auth/refresh`, `/auth/oauth/exchange`, `/auth/forgot-password`, `/auth/reset-password`, and `/auth/verify-email/*`.
- Set `APP_RATE_LIMIT_STORE=redis` (with `REDIS_HOST`, `REDIS_PORT`, optional `REDIS_PASSWORD`) for atomic Lua-backed rate limiting across multiple backend replicas. Defaults to `memory`.

## 6. Local run

Keep `.env` out of Git, then run:

```bash
docker compose up -d --build
```

Open `http://localhost:5173`. Flyway automatically runs migrations `V1` through `V5` on startup and Hibernate validates the schema (`ddl-auto: validate`).
