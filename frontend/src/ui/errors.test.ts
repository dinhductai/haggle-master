import { afterEach, describe, expect, it } from 'vitest';
import { ApiError } from '../api/api';
import { setLocale } from '../i18n/i18n';
import { errorText } from './errors';

describe('errorText', () => {
  afterEach(() => setLocale('vi'));

  it('explains API errors by their code in the chosen language', () => {
    const error = new ApiError(402, 'INSUFFICIENT_PIGGY', 'piggy bank has 3000');
    setLocale('vi');
    expect(errorText(error)).toBe('Heo đất không đủ tiền.');
    setLocale('en');
    expect(errorText(error)).not.toBe('Heo đất không đủ tiền.');
    expect(errorText(error)).not.toContain('error.');
  });

  it('falls back to the message of other errors', () => {
    expect(errorText(new Error('boom'))).toBe('boom');
    expect(errorText('plain')).toBe('plain');
  });
});
