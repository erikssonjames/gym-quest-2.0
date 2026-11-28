import { getSession, resetSessionForTests } from '@/auth/session';

import { authorizedFetch } from './client';

jest.mock('expo-crypto', () => ({
  randomUUID: () => jest.requireActual('node:crypto').randomUUID(),
}));

jest.mock('expo-secure-store', () => {
  const stored = new Map<string, string>();
  return {
    getItemAsync: async (key: string) => stored.get(key) ?? null,
    setItemAsync: async (key: string, value: string) => void stored.set(key, value),
    deleteItemAsync: async (key: string) => void stored.delete(key),
  };
});

const inAnHour = () => new Date(Date.now() + 3_600_000).toISOString();
const aMomentAgo = () => new Date(Date.now() - 1_000).toISOString();

function signIn(accessToken: string, accessTokenExpiresAt: string, refreshToken = 'refresh-1') {
  resetSessionForTests({
    status: 'signedIn',
    tokens: { accessToken, accessTokenExpiresAt, refreshToken },
    restored: false,
  });
}

/** Stands in for the backend: answers each call with `respond`, and records what was sent. */
function backend(respond: (request: { path: string; authorization: string | null; body: string }) => Response) {
  const calls: { path: string; authorization: string | null; body: string }[] = [];
  globalThis.fetch = jest.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const request = input instanceof Request ? input : new Request(input, init);
    const call = {
      path: new URL(request.url).pathname,
      authorization: request.headers.get('Authorization'),
      body: await request.text(),
    };
    calls.push(call);
    return respond(call);
  }) as typeof fetch;
  return calls;
}

const newTokens = (n: number) =>
  Response.json({
    accessToken: `access-${n}`,
    accessTokenExpiresAt: inAnHour(),
    refreshToken: `refresh-${n}`,
  });

describe('authorizedFetch', () => {
  it('sends the access token with a request', async () => {
    signIn('access-1', inAnHour());
    const calls = backend(() => Response.json({}));

    await authorizedFetch(new Request('http://api.test/api/v1/me'));

    expect(calls).toHaveLength(1);
    expect(calls[0].authorization).toBe('Bearer access-1');
  });

  it('sends no token to the sign-in endpoints, and none when signed out', async () => {
    signIn('access-1', inAnHour());
    const calls = backend(() => Response.json({}));
    await authorizedFetch(new Request('http://api.test/api/v1/auth/login', { method: 'POST' }));

    resetSessionForTests({ status: 'signedOut' });
    await authorizedFetch(new Request('http://api.test/api/v1/meta'));

    expect(calls.map((call) => call.authorization)).toEqual([null, null]);
  });

  it('renews a token that is about to expire before using it', async () => {
    signIn('access-1', aMomentAgo());
    const calls = backend((call) => (call.path.endsWith('/refresh') ? newTokens(2) : Response.json({})));

    await authorizedFetch(new Request('http://api.test/api/v1/me'));

    expect(calls.map((call) => call.path)).toEqual(['/api/v1/auth/refresh', '/api/v1/me']);
    expect(JSON.parse(calls[0].body)).toEqual({ refreshToken: 'refresh-1' });
    expect(calls[1].authorization).toBe('Bearer access-2');
    expect(getSession()).toMatchObject({ tokens: { refreshToken: 'refresh-2' } });
  });

  it('renews once and repeats the request when the backend rejects the token', async () => {
    signIn('access-1', inAnHour());
    const calls = backend((call) => {
      if (call.path.endsWith('/refresh')) {
        return newTokens(2);
      }
      return call.authorization === 'Bearer access-2'
        ? Response.json({ ok: true })
        : new Response(null, { status: 401 });
    });

    const response = await authorizedFetch(
      new Request('http://api.test/api/v1/me', { method: 'PATCH', body: '{"username":"sam"}' })
    );

    expect(response.status).toBe(200);
    expect(calls.map((call) => call.path)).toEqual(['/api/v1/me', '/api/v1/auth/refresh', '/api/v1/me']);
    // The repeated request carries the same body as the first.
    expect(calls[2].body).toBe('{"username":"sam"}');
  });

  it('shares one renewal between requests rejected at the same time', async () => {
    signIn('access-1', inAnHour());
    const calls = backend((call) => {
      if (call.path.endsWith('/refresh')) {
        return newTokens(2);
      }
      return call.authorization === 'Bearer access-2'
        ? Response.json({})
        : new Response(null, { status: 401 });
    });

    const responses = await Promise.all([
      authorizedFetch(new Request('http://api.test/api/v1/me')),
      authorizedFetch(new Request('http://api.test/api/v1/me/sessions')),
    ]);

    expect(responses.map((response) => response.status)).toEqual([200, 200]);
    expect(calls.filter((call) => call.path.endsWith('/refresh'))).toHaveLength(1);
  });

  it('tries once more with a new token when the old one says the account is banned', async () => {
    signIn('access-1', inAnHour());
    const banned = () => Response.json({ code: 'account_banned' }, { status: 403 });
    // The ban was lifted since the token was issued: the next token is let in.
    const calls = backend((call) => {
      if (call.path.endsWith('/refresh')) {
        return newTokens(2);
      }
      return call.authorization === 'Bearer access-2' ? Response.json({ ok: true }) : banned();
    });

    const response = await authorizedFetch(new Request('http://api.test/api/v1/progression'));

    expect(response.status).toBe(200);
    expect(calls.map((call) => call.path)).toEqual([
      '/api/v1/progression',
      '/api/v1/auth/refresh',
      '/api/v1/progression',
    ]);
  });

  it('hands on the refusal when the account is still banned, and when it is another refusal', async () => {
    signIn('access-1', inAnHour());
    const calls = backend((call) => {
      if (call.path.endsWith('/refresh')) {
        return newTokens(2);
      }
      return call.path.endsWith('/admin/reviews')
        ? Response.json({ code: 'forbidden' }, { status: 403 })
        : Response.json({ code: 'account_banned' }, { status: 403 });
    });

    const stillBanned = await authorizedFetch(new Request('http://api.test/api/v1/progression'));
    const notAllowed = await authorizedFetch(new Request('http://api.test/api/v1/admin/reviews'));

    expect(stillBanned.status).toBe(403);
    expect(await stillBanned.json()).toEqual({ code: 'account_banned' });
    expect(notAllowed.status).toBe(403);
    // One renewal and one more try for the ban; a plain "not allowed" is taken as it is.
    expect(calls.map((call) => call.path)).toEqual([
      '/api/v1/progression',
      '/api/v1/auth/refresh',
      '/api/v1/progression',
      '/api/v1/admin/reviews',
    ]);
  });

  it('signs the device out when the session cannot be renewed', async () => {
    signIn('access-1', inAnHour());
    backend(() => new Response(null, { status: 401 }));

    const response = await authorizedFetch(new Request('http://api.test/api/v1/me'));

    expect(response.status).toBe(401);
    expect(getSession()).toEqual({ status: 'signedOut' });
  });

  it('stays signed in when the renewal could not reach the backend', async () => {
    signIn('access-1', aMomentAgo());
    globalThis.fetch = jest.fn(async () => {
      throw new TypeError('Network request failed');
    }) as typeof fetch;

    await expect(authorizedFetch(new Request('http://api.test/api/v1/me'))).rejects.toThrow(
      'Network request failed'
    );
    expect(getSession().status).toBe('signedIn');
  });
});
