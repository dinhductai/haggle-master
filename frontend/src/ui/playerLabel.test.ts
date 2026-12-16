import { afterEach, describe, expect, it } from 'vitest';
import type { PlayerView } from '../api/types';
import { setLocale } from '../i18n/i18n';
import { playerLabel } from './playerLabel';

const base: PlayerView = {
  playerId: 'p',
  kind: 'GUEST',
  displayName: null,
  guestTag: 4821,
  piggyBalance: 0,
  skills: [],
  stats: { daysPlayed: 0, courtWins: 0, punishments: 0, bestSavings: 0 },
};

describe('playerLabel', () => {
  afterEach(() => setLocale('vi'));

  it('names a guest by tag in both languages', () => {
    setLocale('vi');
    expect(playerLabel(base)).toBe('Khách 4821');
    setLocale('en');
    expect(playerLabel(base)).toBe('Guest 4821');
  });

  it('shows the name a user chose, as typed', () => {
    const user = { ...base, kind: 'USER' as const, displayName: 'Tài', guestTag: null };
    setLocale('en');
    expect(playerLabel(user)).toBe('Tài');
  });

  it('falls back to a generic word when a user has no name', () => {
    const user = { ...base, kind: 'USER' as const, displayName: null, guestTag: null };
    setLocale('vi');
    expect(playerLabel(user)).toBe('Tài khoản');
  });
});
