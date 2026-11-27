import { QueryClient } from '@tanstack/react-query';

import { ApiError } from './errors';

/** The app's one cache of server state. A module-level value, so sign-in and sign-out can reach it. */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // An answer from the backend (4xx) will not change by asking again; a failed connection might.
      retry: (failures, error) => !(error instanceof ApiError) && failures < 2,
    },
  },
});
