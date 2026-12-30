import { describe, expect, it } from 'vitest';
import { isTaskOverdue, parseApiErrorMessage, utf8ByteLength, validateNewPassword } from './validation';

describe('validation utilities', () => {
  it('enforces BCrypt 72 UTF-8 byte limit even with multi-byte emoji', () => {
    const multibyte = '😀'.repeat(19); // 19 chars, 76 UTF-8 bytes
    expect(utf8ByteLength(multibyte)).toBe(76);
    expect(validateNewPassword(multibyte, multibyte)).toContain('72 UTF-8 bytes');
  });

  it('rejects short or mismatched passwords and accepts valid ones', () => {
    expect(validateNewPassword('short', 'short')).toContain('at least 8');
    expect(validateNewPassword('ValidPass1!', 'Different!')).toBe('Passwords do not match.');
    expect(validateNewPassword('ValidPass1!', 'ValidPass1!')).toBeNull();
  });

  it('computes overdue status against supplied local date', () => {
    expect(isTaskOverdue('2026-12-29', 'TODO', '2026-12-30')).toBe(true);
    expect(isTaskOverdue('2026-12-29', 'DONE', '2026-12-30')).toBe(false);
    expect(isTaskOverdue('2026-12-30', 'TODO', '2026-12-30')).toBe(false);
  });

  it('extracts message from structured JSON errors or falls back to raw text', () => {
    expect(parseApiErrorMessage('{"message":"Not found"}', 404)).toBe('Not found');
    expect(parseApiErrorMessage('plain error', 500)).toBe('plain error');
    expect(parseApiErrorMessage('', 502)).toBe('Request failed (502).');
  });
});
