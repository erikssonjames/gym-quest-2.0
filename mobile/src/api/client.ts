import createClient, { type Middleware } from 'openapi-fetch';

import { freshAccessToken, renewAccessToken } from '@/auth/session';

import { apiBaseUrl, correlationHeaders } from './context';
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

/**
 * Sends a request as the signed-in user. The access token is renewed first if it is about to expire,
 * and once more if the backend rejects it anyway (the request is then repeated). Endpoints under
 * /api/v1/auth take no token: they are how one is obtained.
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
  if (response.status !== 401) {
    return response;
  }

  const renewed = await renewAccessToken(token);
  if (!renewed) {
    return response;
  }
  again.headers.set('Authorization', `Bearer ${renewed}`);
  return fetch(again);
}

/** Typed client generated from api/openapi.json. Regenerate the types with `pnpm api:generate`. */
export const api = createClient<paths>({ baseUrl: apiBaseUrl, fetch: authorizedFetch });
api.use(correlation);
