import { useQueries, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';
import { CHECKS } from '@/integrity/api';
import { BADGES, QUESTS } from '@/quests/keys';
import { LEADERBOARDS, RECORDS } from '@/records/keys';
import { FEED, PROFILES } from '@/social/keys';

/**
 * What the app asks the backend about XP, levels and ranks. Levels are worked out by the backend:
 * the app shows what it is told and never computes one. The answers are also kept on the phone
 * (see `api/persistence.ts`), so the level card is there without a connection.
 */

export type Progression = components['schemas']['Progression'];
export type SkillProgress = components['schemas']['SkillProgress'];
export type Skill = SkillProgress['skill'];
export type WorkoutXp = components['schemas']['WorkoutXp'];

const PROGRESSION = ['progression'] as const;

/** The backend answers for at most this many workouts at once. */
const MAX_WORKOUTS = 50;

/** The player's levels, rank and XP. */
export function useProgression() {
  return useQuery({
    queryKey: [...PROGRESSION, 'me'],
    queryFn: async () => unwrap(await api.GET('/api/v1/progression')),
  });
}

function workoutXpQuery(workoutIds: string[]) {
  return {
    queryKey: [...PROGRESSION, 'workouts', ...workoutIds],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/progression/workouts', {
          params: { query: { workoutId: workoutIds } },
        })
      ),
    enabled: workoutIds.length > 0,
    // A list that changed asks again; until the answer is in, the amounts already known stay up.
    placeholderData: (previous: WorkoutXp[] | undefined) => previous,
  };
}

/**
 * What finished workouts paid, by workout id. A workout that has not been paid yet, or that the
 * backend does not know, is not in the map. One whose XP is held is, with `heldXp` in place of `xp`. The ids are asked about in groups, so a list that grows
 * a page at a time only asks about the new page.
 */
export function useWorkoutXp(workoutIds: string[]): Map<string, WorkoutXp> {
  const groups: string[][] = [];
  for (let start = 0; start < workoutIds.length; start += MAX_WORKOUTS) {
    groups.push(workoutIds.slice(start, start + MAX_WORKOUTS));
  }
  return useQueries({
    queries: groups.map(workoutXpQuery),
    combine: (results) =>
      new Map(results.flatMap((result) => result.data ?? []).map((paid) => [paid.workoutId, paid])),
  });
}

/** How long after a workout was stored, or deleted, the backend has usually settled its XP. */
const SETTLE_MS = [600, 3000];

let settling: ReturnType<typeof setTimeout>[] = [];

/**
 * Asks for the XP again once a change to it has had time to land. The backend looks a finished
 * workout over and pays it, and takes back a deleted one, a moment after it answers the request
 * that caused it, so asking at once would get the old numbers. Asks twice, in case the first was
 * still too early. What the backend noted about a workout arrives with its XP, so that is asked
 * for again too, and so are the quests, the badges and the records, which count the same workouts,
 * and the feed, which a milestone posts itself to.
 */
export function refreshProgressionSoon(): void {
  settling.forEach(clearTimeout);
  settling = SETTLE_MS.map((delay) =>
    setTimeout(() => {
      queryClient.invalidateQueries({ queryKey: PROGRESSION });
      queryClient.invalidateQueries({ queryKey: CHECKS });
      queryClient.invalidateQueries({ queryKey: QUESTS });
      queryClient.invalidateQueries({ queryKey: BADGES });
      queryClient.invalidateQueries({ queryKey: RECORDS });
      queryClient.invalidateQueries({ queryKey: LEADERBOARDS });
      queryClient.invalidateQueries({ queryKey: FEED });
      queryClient.invalidateQueries({ queryKey: PROFILES });
    }, delay)
  );
}
