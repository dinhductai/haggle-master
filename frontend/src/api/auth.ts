import type { Locale } from '../i18n/i18n';

/** Where the BFF starts the Keycloak sign-in (docs/04-api.md section 1). */
export const LOGIN_PATH = '/oauth2/authorization/keycloak';

/** The sign-in page, shown by Keycloak in the game's language. */
export function loginUrl(locale: Locale): string {
  return `${LOGIN_PATH}?ui_locales=${locale}`;
}

/** The BFF sends the browser back to `/?login=failed` when Keycloak refused the sign-in. */
export function loginFailed(search: string): boolean {
  return new URLSearchParams(search).get('login') === 'failed';
}
