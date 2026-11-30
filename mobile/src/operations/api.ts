import { useMutation, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

/**
 * What an admin asks the backend about itself: what the data health checks found, how the
 * scheduled jobs last fared, and what is still waiting. The backend works all of it out; the app
 * shows the sentences and the numbers it is sent. Never kept on the phone.
 */

export type Operations = components['schemas']['Operations'];
export type DataCheck = components['schemas']['DataCheck'];
export type JobRun = components['schemas']['JobRun'];

const OPERATIONS = ['operations'] as const;

/** For admins: how the service is doing. Asked again once a minute while the screen is open. */
export function useOperations() {
  return useQuery({
    queryKey: OPERATIONS,
    queryFn: async () => unwrap(await api.GET('/api/v1/admin/operations')),
    refetchInterval: 60_000,
  });
}

/** For admins: runs the data health checks now, which otherwise happens once an hour. */
export function useRunChecks() {
  return useMutation({
    mutationFn: async () => unwrap(await api.POST('/api/v1/admin/operations/checks')),
    onSuccess: (operations) => queryClient.setQueryData<Operations>(OPERATIONS, operations),
  });
}
