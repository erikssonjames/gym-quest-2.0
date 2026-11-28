import { QueryClient } from '@tanstack/react-query';

import { ApiError } from './errors';

/** How long an answer from the backend is kept, in memory and on the phone, without being asked for. */
export const CACHE_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;

/** The app's one cache of server state. A module-level value, so sign-in and sign-out can reach it. */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // An answer from the backend (4xx) will not change by asking again; a failed connection might.
      retry: (failures, error) => !(error instanceof ApiError) && failures < 2,
      // Must not be shorter than the copy on the phone lives, or a restored answer is dropped at once.
      gcTime: CACHE_LIFETIME_MS,
    },
  },
});
