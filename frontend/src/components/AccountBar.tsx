import { useState } from 'react';
import { CheckCircle2, Globe, MailCheck } from 'lucide-react';
import type { UserProfile } from '../types/models';

const COMMON_TIMEZONES = [
  'UTC',
  'Asia/Kolkata',
  'America/New_York',
  'America/Chicago',
  'America/Denver',
  'America/Los_Angeles',
  'Europe/London',
  'Europe/Berlin',
  'Asia/Singapore',
  'Asia/Tokyo',
  'Australia/Sydney',
];

interface AccountBarProps {
  profile: UserProfile | null;
  onUpdateTimezone: (timezone: string) => Promise<void>;
  onRequestVerify: () => Promise<string | null>;
  onConfirmVerify: (otp: string) => Promise<boolean>;
}

export function AccountBar({
  profile,
  onUpdateTimezone,
  onRequestVerify,
  onConfirmVerify,
}: AccountBarProps) {
  const [showOtp, setShowOtp] = useState(false);
  const [otp, setOtp] = useState('');
  const [info, setInfo] = useState('');
  const [busy, setBusy] = useState(false);

  if (!profile) {
    return null;
  }

  const detectedZone = (() => {
    try {
      return Intl.DateTimeFormat().resolvedOptions().timeZone;
    } catch {
      return 'UTC';
    }
  })();
  const timezoneOptions = Array.from(new Set([profile.timezone, detectedZone, ...COMMON_TIMEZONES])).filter(Boolean);

  async function handleSendOtp() {
    setBusy(true);
    setInfo('');
    try {
      const msg = await onRequestVerify();
      if (msg) {
        setInfo(msg);
        setShowOtp(true);
      }
    } finally {
      setBusy(false);
    }
  }

  async function handleConfirmOtp() {
    if (!/^\d{6}$/.test(otp)) {
      setInfo('Enter the 6-digit code sent to your email.');
      return;
    }
    setBusy(true);
    setInfo('');
    try {
      const ok = await onConfirmVerify(otp);
      if (ok) {
        setShowOtp(false);
        setOtp('');
        setInfo('Email verified.');
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="account-bar" aria-label="Account status and timezone">
      <div className="account-meta">
        <strong>{profile.username}</strong>
        {profile.emailVerified ? (
          <span className="verified-pill">
            <CheckCircle2 size={13} /> Verified
          </span>
        ) : (
          <span className="unverified-pill">
            <MailCheck size={13} /> Email unverified
            {!showOtp && (
              <button type="button" className="mini-btn" disabled={busy} onClick={handleSendOtp}>
                Verify email
              </button>
            )}
          </span>
        )}
        {showOtp && !profile.emailVerified && (
          <span className="verify-inline">
            <input
              aria-label="Email verification OTP"
              inputMode="numeric"
              maxLength={6}
              placeholder="6-digit OTP"
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
            />
            <button type="button" className="mini-btn" disabled={busy} onClick={handleConfirmOtp}>
              Confirm
            </button>
          </span>
        )}
        {info && <small className="account-info">{info}</small>}
      </div>

      <label className="tz-picker">
        <Globe size={14} />
        <select
          aria-label="User timezone"
          value={profile.timezone}
          onChange={(e) => onUpdateTimezone(e.target.value)}
        >
          {timezoneOptions.map((tz) => (
            <option key={tz} value={tz}>
              {tz}
            </option>
          ))}
        </select>
      </label>
    </section>
  );
}
