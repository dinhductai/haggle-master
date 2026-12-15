import { Api } from './api/api';
import { devSubject } from './api/devSubject';
import { Overlay } from './ui/overlay';

/** Services every scene shares, created once in main.ts. */
export interface App {
  api: Api;
  overlay: Overlay;
}

export const app = {} as App;

export function createApi(): Api {
  return new Api({
    fetch: fetch.bind(window),
    cookies: () => document.cookie,
    // Dev builds only: production has no dev-noauth game-service, and this branch is removed.
    ...(import.meta.env.DEV
      ? { devSubject: () => devSubject(localStorage, () => crypto.randomUUID()) }
      : {}),
  });
}
