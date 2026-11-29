import createClient, { type Middleware } from 'openapi-fetch';

import { freshAccessToken, renewAccessToken } from '@/auth/session';

import { apiBaseUrl, correlationHeaders } from './context';
import { queryClient } from './query-client';
import type { paths } from './schema';

export { apiBaseUrl } from './context';
export { ApiError, toApiError } from './errors';

const correlation: Middleware = {
  onRequest({ request }) {
    for (const [name, value] of Object.entries(correlationHeaders())) {
      request.headers.set(name, value);
    }
    return request;
  },
};

/** Whether the backend refused a request because the token says its account is banned. */
async function refusedAsBanned(response: Response): Promise<boolean> {
  if (response.status !== 403) {
    return false;
  }
  try {
    const problem = (await response.clone().json()) as { code?: string };
    return problem.code === 'account_banned';
  } catch {
    return false;
  }
}

/**
 * Sends a request as the signed-in user. The access token is renewed first if it is about to expire,
 * and once more if the backend rejects it anyway (the request is then repeated). Endpoints under
 * /api/v1/auth take no token: they are how one is obtained.
 *
 * A token also says whether its account is banned, and goes on saying so until it is renewed. So
 * a request refused for that is tried once more with a new token: a ban that was lifted is then
 * over at once. Either way the account is asked for again, which is what shows or hides the ban.
 */
export async function authorizedFetch(request: Request): Promise<Response> {
  if (new URL(request.url).pathname.startsWith('/api/v1/auth/')) {
    return fetch(request);
  }
  const token = await freshAccessToken();
  if (!token) {
    return fetch(request);
  }

  // A request can be sent only once, so keep a copy in case it has to be repeated.
  const again = request.clone();
  request.headers.set('Authorization', `Bearer ${token}`);
  const response = await fetch(request);
  const banned = await refusedAsBanned(response);
  if (response.status !== 401 && !banned) {
    return response;
  }

  const renewed = await renewAccessToken(token);
  if (banned) {
    queryClient.invalidateQueries({ queryKey: ['me'], exact: true });
  }
  if (!renewed || (banned && renewed === token)) {
    return response;
  }
  again.headers.set('Authorization', `Bearer ${renewed}`);
  return fetch(again);
}

/** Typed client generated from api/openapi.json. Regenerate the types with `pnpm api:generate`. */
export const api = createClient<paths>({ baseUrl: apiBaseUrl, fetch: authorizedFetch });
api.use(correlation);
