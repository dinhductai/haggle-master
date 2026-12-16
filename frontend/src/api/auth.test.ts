import { describe, expect, it } from 'vitest';
import { loginFailed, loginUrl } from './auth';

describe('auth', () => {
  it('asks Keycloak for the game language', () => {
    expect(loginUrl('vi')).toBe('/oauth2/authorization/keycloak?ui_locales=vi');
    expect(loginUrl('en')).toBe('/oauth2/authorization/keycloak?ui_locales=en');
  });

  it('spots a refused sign-in in the query string', () => {
    expect(loginFailed('?login=failed')).toBe(true);
    expect(loginFailed('?x=1&login=failed')).toBe(true);
    expect(loginFailed('')).toBe(false);
    expect(loginFailed('?login=ok')).toBe(false);
  });
});
