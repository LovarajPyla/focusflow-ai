# FocusFlow AI authentication setup

The authentication UI supports username/password sign-in, account registration, email OTP password recovery, and Google OAuth sign-in. The application never contains provider credentials in source control.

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

6. Restart the backend. The **Continue with Google** control appears only when a Google client ID is configured.

Google sign-in uses the authorization-code flow handled by Spring Security. FocusFlow accepts only a Google identity with a verified email. A verified Google email is linked to an existing account with that recovery email; otherwise a new Google-linked account is created.

For production, register the production HTTPS callback URI in Google Cloud Console and set `APP_FRONTEND_URL` to the production frontend origin. Keep the client secret private; never put it in a Vite `VITE_*` variable or commit it.

## 2. Email OTP password recovery

Registration now requires a recovery email. Forgot-password sends a six-digit code to that address. Codes expire after 10 minutes and are invalidated after five incorrect attempts. The reset endpoint updates the BCrypt password hash and clears the OTP. The forgot-password response does not disclose whether an email address belongs to an account.

Configure an SMTP provider in your local, untracked `.env` file. For a Gmail mailbox, enable 2-Step Verification and create a Google **App Password**; use that App Password rather than your normal Google account password:

```dotenv
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your-sending-address@gmail.com
SMTP_PASSWORD=your-16-character-app-password
APP_MAIL_FROM=your-sending-address@gmail.com
```

The sender address must be permitted by the SMTP account. Restart the backend after changing environment variables. Without working SMTP credentials, password-reset email delivery is unavailable; the UI will show a delivery error rather than pretending that an OTP was sent.

## 3. Local run

Keep `.env` out of Git. Then run:

```bash
docker compose up -d --build backend frontend
```

Open `http://localhost:5173`.

## 4. Account and security behavior

- Usernames are case-insensitive and unique.
- Passwords require at least 8 characters. BCrypt's 72-byte input limit is enforced server-side.
- Five failed password attempts lock the account for 24 hours.
- A successful password login resets the failed-attempt counter.
- Registration returns to the sign-in screen; it does not issue a session.
- Reset codes are hashed before storage and are time-limited.
- Google OAuth credentials and SMTP credentials belong in environment variables or a secrets manager, never in Git.

Existing rows are retained. The backend's Hibernate schema update adds the nullable recovery-email and Google-subject columns to the existing user table; existing users should add a recovery email through an account-management workflow before using email-based password recovery.
