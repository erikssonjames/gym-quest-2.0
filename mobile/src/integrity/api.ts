import { useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { ApiError, unwrap } from '@/api/errors';
import type { components } from '@/api/schema';

/**
 * What the app asks the backend about its plausibility check: what was noted about one of the
 * player's workouts. The backend decides all of it; the app shows the sentences it is sent. Held
 * XP is decided in the review queue (`moderation/api.ts`).
 */

export type WorkoutCheck = components['schemas']['WorkoutCheck'];
export type WorkoutNote = components['schemas']['WorkoutNote'];

/** Everything asked of integrity is kept under this key. `progression/api.ts` refreshes it with the XP. */
export const CHECKS = ['integrity'] as const;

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
