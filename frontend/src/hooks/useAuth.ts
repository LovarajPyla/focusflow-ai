import { useCallback, useEffect, useState } from 'react';
import type { FocusFlowApi } from '../api/focusflowApi';
import type { AuthMode } from '../types/models';
import { validateNewPassword } from '../utils/validation';

const OAUTH_ERROR_MESSAGES: Record<string, string> = {
  google_email_not_verified: 'Google did not provide a verified email address.',
  account_email_unverified:
    'An unverified account already uses this email. Please reset your password via email OTP first to verify ownership.',
  google_identity_conflict: 'This email is already linked to a different Google account.',
};

export function useAuth(api: FocusFlowApi, token: string, setToken: (next: string) => void) {
  const [authMode, setAuthMode] = useState<AuthMode>('login');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [otp, setOtp] = useState('');
  const [authMessage, setAuthMessage] = useState('');
  const [authBusy, setAuthBusy] = useState(false);
  const [googleEnabled, setGoogleEnabled] = useState(false);
  const [bootstrapping, setBootstrapping] = useState(true);

  useEffect(() => {
    let active = true;

    api.auth
      .config()
      .then((cfg) => active && setGoogleEnabled(Boolean(cfg.googleEnabled)))
      .catch(() => active && setGoogleEnabled(false));

    const hash = new URLSearchParams(window.location.hash.slice(1));
    const oauthCode = hash.get('oauth_code');
    const oauthError = hash.get('auth_error');

    if (oauthCode) {
      window.history.replaceState(null, '', window.location.pathname + window.location.search);
      api.auth
        .exchangeOAuthCode(oauthCode)
        .then((session) => {
          if (active && session.accessToken) {
            setToken(session.accessToken);
          }
        })
        .catch(() => {
          if (active) {
            setAuthMessage('Google sign-in code expired or was already used. Please try again.');
          }
        })
        .finally(() => active && setBootstrapping(false));
      return () => {
        active = false;
      };
    }

    if (oauthError) {
      window.history.replaceState(null, '', window.location.pathname + window.location.search);
      setAuthMessage(
        OAUTH_ERROR_MESSAGES[oauthError] ?? 'Google sign-in could not be completed. Please try again.',
      );
      setBootstrapping(false);
      return () => {
        active = false;
      };
    }

    // Silently restore session from the HttpOnly refresh cookie on page reload.
    api.auth
      .refresh()
      .then((session) => {
        if (active && session.accessToken) {
          setToken(session.accessToken);
        }
      })
      .catch(() => {
        // No active refresh cookie; stay on sign-in screen.
      })
      .finally(() => active && setBootstrapping(false));

    return () => {
      active = false;
    };
  }, [api, setToken]);

  const switchMode = useCallback((next: AuthMode) => {
    setAuthMessage('');
    if (next === 'register' || next === 'forgot' || next === 'reset') {
      setPassword('');
      setConfirmPassword('');
    }
    if (next !== 'reset') {
      setOtp('');
    }
    setAuthMode(next);
  }, []);

  const submit = useCallback(async () => {
    if (authBusy) return;
    setAuthMessage('');
    setAuthBusy(true);
    try {
      if (authMode === 'login') {
        if (!username.trim() || !password) {
          throw new Error('Enter your username and password.');
        }
        const data = await api.auth.login(username.trim(), password);
        if (!data.accessToken) {
          throw new Error('The server response did not contain an access token.');
        }
        setPassword('');
        setToken(data.accessToken);
        setAuthMessage('');
        return;
      }

      if (authMode === 'register') {
        if (!/^[a-z0-9._-]{3,30}$/i.test(username.trim())) {
          throw new Error('Username must be 3–30 letters, numbers, dots, underscores or hyphens.');
        }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
          throw new Error('Enter a valid email address for account recovery.');
        }
        const pwError = validateNewPassword(password, confirmPassword);
        if (pwError) throw new Error(pwError);

        const message = await api.auth.register(username.trim(), email.trim(), password, confirmPassword);
        setAuthMode('login');
        setPassword('');
        setConfirmPassword('');
        setAuthMessage(message || 'Account created. Please sign in.');
        return;
      }

      if (authMode === 'forgot') {
        if (!email.trim()) {
          throw new Error('Enter the recovery email address.');
        }
        const message = await api.auth.forgotPassword(email.trim());
        setAuthMode('reset');
        setOtp('');
        setPassword('');
        setConfirmPassword('');
        setAuthMessage(message || 'If an account exists, a reset code has been sent.');
        return;
      }

      if (!email.trim() || !/^\d{6}$/.test(otp)) {
        throw new Error('Enter your email address and the six-digit code.');
      }
      const pwError = validateNewPassword(password, confirmPassword);
      if (pwError) throw new Error(pwError);

      const message = await api.auth.resetPassword(email.trim(), otp, password, confirmPassword);
      setAuthMode('login');
      setPassword('');
      setConfirmPassword('');
      setOtp('');
      setAuthMessage(message || 'Password updated. Please sign in.');
    } catch (error) {
      const detail = error instanceof Error ? error.message : 'Unexpected error. Please try again.';
      setAuthMessage(
        detail.includes('Failed to fetch')
          ? 'Cannot reach the FocusFlow backend. Check that the backend service is running.'
          : detail,
      );
    } finally {
      setAuthBusy(false);
    }
  }, [api, authBusy, authMode, confirmPassword, email, otp, password, setToken, username]);

  return {
    token,
    bootstrapping,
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
    setAuthMessage,
    authBusy,
    googleEnabled,
    submit,
  };
}
