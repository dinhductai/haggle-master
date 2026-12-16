import { describe, expect, it, vi } from 'vitest';
import { Api, ApiError, readCookie } from './api';

const json = (status: number, body: unknown, type = 'application/json'): Response =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': type } });

function apiWith(
  response: Response | Error | (() => Response),
  extra: Partial<ConstructorParameters<typeof Api>[0]> = {},
) {
  const fetch = vi.fn(async () => {
    if (response instanceof Error) {
      throw response;
    }
    return typeof response === 'function' ? response() : response;
  });
  return { api: new Api({ fetch, cookies: () => '', ...extra }), fetch };
}

describe('Api', () => {
  it('posts JSON with same-origin credentials', async () => {
    const { api, fetch } = apiWith(json(200, { sessionId: 's1' }));

    await api.offer('s1', 50_000);

    expect(fetch).toHaveBeenCalledWith('/api/court-sessions/s1/offers', {
      method: 'POST',
      headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
      credentials: 'same-origin',
      body: '{"amount":50000}',
    });
  });

  it('reads the problem+json code of a failure', async () => {
    const { api } = apiWith(
      json(
        402,
        { status: 402, code: 'INSUFFICIENT_CASH', detail: 'Price exceeds cash left' },
        'application/problem+json',
      ),
    );

    await expect(api.accept('s1')).rejects.toMatchObject({
      status: 402,
      code: 'INSUFFICIENT_CASH',
      message: 'Price exceeds cash left',
    });
  });

  it('treats a body without a code as an internal error', async () => {
    const { api } = apiWith(new Response('<html>Bad gateway</html>', { status: 502 }));

    await expect(api.me()).rejects.toMatchObject({ status: 502, code: 'INTERNAL_ERROR' });
  });

  it('reports a network failure as NETWORK_ERROR', async () => {
    const { api } = apiWith(new TypeError('Failed to fetch'));

    const error = await api.me().catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).code).toBe('NETWORK_ERROR');
  });

  it('returns null when there is no day in progress', async () => {
    const { api } = apiWith(json(404, { code: 'DAY_NOT_FOUND', detail: 'none' }));

    await expect(api.currentDay()).resolves.toBeNull();
  });

  it('sends the CSRF token on writes only, and never an identity of its own', async () => {
    const { api, fetch } = apiWith(() => json(200, {}), {
      cookies: () => 'theme=dark; XSRF-TOKEN=abc%3D',
    });

    await api.startDay();
    await api.me();

    const headers = (call: number) =>
      (fetch.mock.calls[call] as unknown as [string, RequestInit])[1].headers;
    expect(headers(0)).toMatchObject({ 'X-XSRF-TOKEN': 'abc=' });
    expect(headers(1)).not.toHaveProperty('X-XSRF-TOKEN');
    for (const call of [0, 1]) {
      expect(headers(call)).not.toHaveProperty('X-Dev-Subject');
      expect(headers(call)).not.toHaveProperty('Authorization');
    }
  });

  it('signs out with the CSRF token and asks for JSON, returning where to go next', async () => {
    const { api, fetch } = apiWith(() => json(200, { redirectUrl: 'http://kc.test/logout?x=1' }), {
      cookies: () => 'XSRF-TOKEN=tok',
    });

    await expect(api.logout()).resolves.toBe('http://kc.test/logout?x=1');

    const [path, init] = fetch.mock.calls[0] as unknown as [string, RequestInit];
    expect(path).toBe('/logout');
    expect(init.method).toBe('POST');
    expect(init.headers).toMatchObject({ Accept: 'application/json', 'X-XSRF-TOKEN': 'tok' });
  });
});

describe('readCookie', () => {
  it('finds a cookie among others', () => {
    expect(readCookie('a=1; XSRF-TOKEN=t; b=2', 'XSRF-TOKEN')).toBe('t');
    expect(readCookie('a=1', 'XSRF-TOKEN')).toBeNull();
  });
});
