import createClient, { type Middleware } from 'openapi-fetch';

import { correlationHeaders } from './context';
import type { paths } from './schema';

export const apiBaseUrl = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

/** A failed API call. `requestId` is what to quote when reporting it; it finds the backend log lines. */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly requestId: string | undefined
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

const correlation: Middleware = {
  onRequest({ request }) {
    for (const [name, value] of Object.entries(correlationHeaders())) {
      request.headers.set(name, value);
    }
    return request;
  },
};

/** Typed client generated from api/openapi.json. Regenerate the types with `pnpm api:generate`. */
export const api = createClient<paths>({ baseUrl: apiBaseUrl });
api.use(correlation);

/** Turns the backend's problem document into an ApiError. */
export function toApiError(problem: unknown, response: Response): ApiError {
  const body = (problem ?? {}) as { detail?: string; title?: string; requestId?: string };
  return new ApiError(
    body.detail ?? body.title ?? `Request failed (${response.status})`,
    response.status,
    body.requestId ?? response.headers.get('X-Request-Id') ?? undefined
  );
}
