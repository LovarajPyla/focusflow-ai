export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_UTF8_BYTES = 72;

export function utf8ByteLength(value: string): number {
  return new TextEncoder().encode(value).length;
}

export function validateNewPassword(password: string, confirmPassword: string): string | null {
  if (password.length < PASSWORD_MIN_LENGTH) {
    return `Password must contain at least ${PASSWORD_MIN_LENGTH} characters.`;
  }
  if (utf8ByteLength(password) > PASSWORD_MAX_UTF8_BYTES) {
    return `Password must be at most ${PASSWORD_MAX_UTF8_BYTES} UTF-8 bytes.`;
  }
  if (password !== confirmPassword) {
    return 'Passwords do not match.';
  }
  return null;
}

export function localIsoDate(now: Date = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function isTaskOverdue(dueDate: string | null | undefined, status: string, today: string = localIsoDate()): boolean {
  return Boolean(status !== 'DONE' && dueDate && dueDate < today);
}

export function parseApiErrorMessage(rawText: string, status: number): string {
  if (!rawText) {
    return `Request failed (${status}).`;
  }
  try {
    const parsed = JSON.parse(rawText) as { message?: string; detail?: string; error?: string };
    return parsed.message || parsed.detail || parsed.error || rawText;
  } catch {
    return rawText;
  }
}
