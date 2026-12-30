import { ArrowRight, Sparkles } from 'lucide-react';
import type { AuthMode } from '../types/models';

interface AuthViewProps {
  apiUrl: string;
  authMode: AuthMode;
  switchMode: (next: AuthMode) => void;
  username: string;
  setUsername: (v: string) => void;
  email: string;
  setEmail: (v: string) => void;
  password: string;
  setPassword: (v: string) => void;
  confirmPassword: string;
  setConfirmPassword: (v: string) => void;
  otp: string;
  setOtp: (v: string) => void;
  authMessage: string;
  authBusy: boolean;
  googleEnabled: boolean;
  onSubmit: () => void;
}

export function AuthView(props: AuthViewProps) {
  const {
    apiUrl,
    authMode,
    switchMode,
    username,
    setUsername,
    email,
    setEmail,
    password,
    setPassword,
    confirmPassword,
    setConfirmPassword,
    otp,
    setOtp,
    authMessage,
    authBusy,
    googleEnabled,
    onSubmit,
  } = props;

  const eyebrow =
    authMode === 'login' ? 'WELCOME BACK' : authMode === 'register' ? 'GET STARTED' : 'ACCOUNT SECURITY';
  const heading =
    authMode === 'login'
      ? 'Sign in'
      : authMode === 'register'
        ? 'Create account'
        : authMode === 'forgot'
          ? 'Reset your password'
          : 'Verify reset code';
  const subtitle =
    authMode === 'login'
      ? 'Your goals are waiting. Sign in to continue.'
      : authMode === 'register'
        ? 'Create your private productivity workspace.'
        : authMode === 'forgot'
          ? 'We’ll send a one-time code to your recovery email.'
          : 'Enter the six-digit code sent to your recovery email and choose a new password.';
  const submitLabel =
    authMode === 'login'
      ? 'Sign in'
      : authMode === 'register'
        ? 'Create account'
        : authMode === 'forgot'
          ? 'Send reset code'
          : 'Update password';

  return (
    <main className="auth-shell">
      <section className="auth-card">
        <div className="auth-brand">
          <span className="auth-logo">
            <Sparkles size={22} />
          </span>
          <div>
            <strong>FocusFlow AI</strong>
            <small>Personal productivity command center</small>
          </div>
        </div>

        <div className="auth-heading">
          <span className="auth-eyebrow">{eyebrow}</span>
          <h1>{heading}</h1>
          <p>{subtitle}</p>
        </div>

        <form
          className="auth-form"
          onSubmit={(event) => {
            event.preventDefault();
            onSubmit();
          }}
        >
          {(authMode === 'login' || authMode === 'register') && (
            <>
              <label htmlFor="auth-username">Username</label>
              <input
                id="auth-username"
                name="username"
                type="text"
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
                minLength={3}
                maxLength={authMode === 'login' ? 254 : 30}
                placeholder="Enter your username"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                required
              />
            </>
          )}

          {(authMode === 'register' || authMode === 'forgot' || authMode === 'reset') && (
            <>
              <label htmlFor="auth-email">Recovery email</label>
              <input
                id="auth-email"
                name="email"
                type="email"
                autoComplete="email"
                placeholder="you@example.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                required
              />
            </>
          )}

          {authMode === 'reset' && (
            <>
              <label htmlFor="auth-otp">6-digit verification code</label>
              <input
                id="auth-otp"
                name="otp"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                placeholder="Enter code"
                value={otp}
                onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                required
              />
            </>
          )}

          {(authMode === 'login' || authMode === 'register' || authMode === 'reset') && (
            <>
              <label htmlFor="auth-password">{authMode === 'reset' ? 'New password' : 'Password'}</label>
              <input
                id="auth-password"
                name="password"
                type="password"
                autoComplete={authMode === 'login' ? 'current-password' : 'new-password'}
                minLength={authMode === 'login' ? 1 : 8}
                maxLength={72}
                placeholder={authMode === 'login' ? 'Enter your password' : 'At least 8 characters'}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
              />
            </>
          )}

          {(authMode === 'register' || authMode === 'reset') && (
            <>
              <label htmlFor="auth-confirm-password">Confirm password</label>
              <input
                id="auth-confirm-password"
                name="confirmPassword"
                type="password"
                autoComplete="new-password"
                minLength={8}
                maxLength={72}
                placeholder="Re-enter your password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
              />
              <p className="auth-hint">Use at least 8 characters (up to 72 UTF-8 bytes).</p>
            </>
          )}

          <button className="auth-submit" type="submit" disabled={authBusy}>
            {authBusy ? 'Please wait…' : submitLabel} <ArrowRight size={18} />
          </button>
          <p className="auth-message" role="alert" aria-live="polite">
            {authMessage}
          </p>
        </form>

        {authMode === 'login' && (
          <>
            <div className="auth-forgot">
              <button type="button" onClick={() => switchMode('forgot')}>
                Forgot password?
              </button>
            </div>
            {googleEnabled && (
              <>
                <div className="auth-divider">
                  <span>OR</span>
                </div>
                <a className="google-submit" href={`${apiUrl}/oauth2/authorization/google`}>
                  <span className="google-g">G</span> Continue with Google
                </a>
              </>
            )}
          </>
        )}

        <div className="auth-switch">
          {authMode === 'login' ? (
            <>
              New to FocusFlow?{' '}
              <button type="button" onClick={() => switchMode('register')}>
                Create an account
              </button>
            </>
          ) : authMode === 'register' ? (
            <>
              Already registered?{' '}
              <button type="button" onClick={() => switchMode('login')}>
                Sign in
              </button>
            </>
          ) : (
            <>
              Remembered your password?{' '}
              <button type="button" onClick={() => switchMode('login')}>
                Back to sign in
              </button>
            </>
          )}
        </div>
        <p className="auth-footer">Secure access to your goals, tasks and approvals.</p>
      </section>
    </main>
  );
}
