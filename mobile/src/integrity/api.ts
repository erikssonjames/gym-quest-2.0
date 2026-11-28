import { useMutation, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { ApiError, unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

/**
 * What the app asks the backend about its plausibility check: what was noted about one of the
 * player's workouts, and, for admins, the held XP that waits for a decision. The backend decides
 * all of it; the app shows the sentences it is sent.
 */

export type WorkoutCheck = components['schemas']['WorkoutCheck'];
export type WorkoutNote = components['schemas']['WorkoutNote'];
export type Hold = components['schemas']['Hold'];

/** Everything asked of integrity is kept under this key. `progression/api.ts` refreshes it with the XP. */
export const CHECKS = ['integrity'] as const;

const HOLDS = [...CHECKS, 'holds'] as const;

/**
 * What the backend noted about a finished workout. `null` while it has not looked at the workout:
 * that takes a moment after the workout was sent, and workouts from before the check have none.
 */
export function useWorkoutCheck(workoutId: string, enabled: boolean) {
  return useQuery({
    queryKey: [...CHECKS, 'workouts', workoutId],
    queryFn: async (): Promise<WorkoutCheck | null> => {
      try {
        return unwrap(
          await api.GET('/api/v1/integrity/workouts/{workoutId}', {
            params: { path: { workoutId } },
          })
        );
      } catch (error) {
        if (error instanceof ApiError && error.code === 'check_not_found') {
          return null;
        }
        throw error;
      }
    },
    enabled,
  });
}

/** For admins: the workouts whose XP waits for a review, the one that has waited longest first. */
export function useHolds() {
  return useQuery({
    queryKey: HOLDS,
    queryFn: async () => unwrap(await api.GET('/api/v1/admin/integrity/holds')),
  });
}

/** For admins: pays held XP, or turns it down. Either way the hold leaves the list. */
export function useDecideHold() {
  return useMutation({
    mutationFn: async (decision: { workoutId: string; approved: boolean }) =>
      unwrap(
        await api.PUT('/api/v1/admin/integrity/holds/{workoutId}/decision', {
          params: { path: { workoutId: decision.workoutId } },
          body: { approved: decision.approved },
        })
      ),
    onSuccess: (_, decision) => {
      queryClient.setQueryData<Hold[]>(HOLDS, (holds = []) =>
        holds.filter((hold) => hold.workoutId !== decision.workoutId)
      );
    },
    // Somebody else decided it first, or the player deleted the workout: the list is out of date.
    onError: () => queryClient.invalidateQueries({ queryKey: HOLDS }),
  });
}
