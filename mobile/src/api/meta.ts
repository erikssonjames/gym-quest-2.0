import { useQuery } from '@tanstack/react-query';

import { api, toApiError } from './client';

/** Which backend build the app is talking to, and the oldest app version it still supports. */
export function useMeta() {
  return useQuery({
    queryKey: ['meta'],
    queryFn: async () => {
      const { data, error, response } = await api.GET('/api/v1/meta');
      if (!data) {
        throw toApiError(error, response);
      }
      return data;
    },
  });
}
