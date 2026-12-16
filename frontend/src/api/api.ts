import type {
  CourtActionResult,
  CourtSessionView,
  DayResultView,
  DayView,
  ErrorCode,
  PlayerView,
  ShopOffer,
} from './types';

/** A failed call, carrying the server's `code` (docs/04-api.md section 7). */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: ErrorCode,
    detail: string,
  ) {
    super(detail);
    this.name = 'ApiError';
  }
}

export interface ApiOptions {
  fetch: typeof fetch;
  /** Cookie string to read the CSRF token from (the BFF sets cookie XSRF-TOKEN). */
  cookies: () => string;
}

const CSRF_COOKIE = 'XSRF-TOKEN';

/** Thin wrapper over fetch: same-origin cookies, CSRF header, problem+json errors. */
export class Api {
  constructor(private readonly options: ApiOptions) {}

  me(): Promise<PlayerView> {
    return this.call('GET', '/api/me');
  }

  startDay(): Promise<DayView> {
    return this.call('POST', '/api/days');
  }

  /** Null when the player has no day in progress. */
  async currentDay(): Promise<DayView | null> {
    try {
      return await this.call<DayView>('GET', '/api/days/current');
    } catch (error) {
      if (error instanceof ApiError && error.code === 'DAY_NOT_FOUND') {
        return null;
      }
      throw error;
    }
  }

  enterStall(dayId: string, stallId: string, itemId: string): Promise<CourtSessionView> {
    return this.call('POST', `/api/days/${dayId}/stalls/${stallId}/enter`, { itemId });
  }

  session(sessionId: string): Promise<CourtSessionView> {
    return this.call('GET', `/api/court-sessions/${sessionId}`);
  }

  offer(sessionId: string, amount: number): Promise<CourtActionResult> {
    return this.call('POST', `/api/court-sessions/${sessionId}/offers`, { amount });
  }

  complain(sessionId: string, complaintId: string): Promise<CourtActionResult> {
    return this.call('POST', `/api/court-sessions/${sessionId}/complaints`, { complaintId });
  }

  accept(sessionId: string): Promise<CourtActionResult> {
    return this.call('POST', `/api/court-sessions/${sessionId}/accept`);
  }

  leave(sessionId: string): Promise<DayView> {
    return this.call('POST', `/api/court-sessions/${sessionId}/leave`);
  }

  goHome(dayId: string): Promise<DayResultView> {
    return this.call('POST', `/api/days/${dayId}/go-home`);
  }

  shopItems(): Promise<ShopOffer[]> {
    return this.call('GET', '/api/shop/items');
  }

  buy(itemId: string): Promise<PlayerView> {
    return this.call('POST', '/api/shop/purchases', { itemId });
  }

  /**
   * Ends the session at the BFF. The BFF answers with Keycloak's sign-out page, which the caller
   * must open itself: fetch cannot follow a redirect to another origin.
   */
  async logout(): Promise<string> {
    const { redirectUrl } = await this.call<{ redirectUrl: string }>('POST', '/logout');
    return redirectUrl;
  }

  private async call<T>(method: 'GET' | 'POST', path: string, body?: unknown): Promise<T> {
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }
    if (method !== 'GET') {
      const token = readCookie(this.options.cookies(), CSRF_COOKIE);
      if (token) {
        headers['X-XSRF-TOKEN'] = token;
      }
    }

    let response: Response;
    try {
      response = await this.options.fetch(path, {
        method,
        headers,
        credentials: 'same-origin',
        ...(body === undefined ? {} : { body: JSON.stringify(body) }),
      });
    } catch (error) {
      throw new ApiError(0, 'NETWORK_ERROR', String(error));
    }
    if (!response.ok) {
      throw await toError(response);
    }
    return (await response.json()) as T;
  }
}

async function toError(response: Response): Promise<ApiError> {
  try {
    const problem = (await response.json()) as { code?: ErrorCode; detail?: string };
    return new ApiError(
      response.status,
      problem.code ?? 'INTERNAL_ERROR',
      problem.detail ?? response.statusText,
    );
  } catch {
    return new ApiError(response.status, 'INTERNAL_ERROR', response.statusText);
  }
}

export function readCookie(cookies: string, name: string): string | null {
  for (const part of cookies.split(';')) {
    const [key, ...value] = part.trim().split('=');
    if (key === name) {
      return decodeURIComponent(value.join('='));
    }
  }
  return null;
}
