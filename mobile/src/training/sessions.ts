import { useWorkoutXp } from '@/progression/api';

import { useWorkoutHistory } from './api';
import { useTraining } from './store';
import { summarise, type WorkoutSummary } from './workout';

/**
 * A finished workout in a list. `waiting` ones are on this phone only, so far. `xp` is what the
 * workout paid, once the backend has paid it; while its XP is held for a review, `held` is set
 * instead.
 */
export type SessionLine = WorkoutSummary & { waiting: boolean; xp?: number; held?: boolean };

/**
 * The finished workouts to list, newest first: the ones this phone has not got through to the
 * backend yet, then the backend's history. A list therefore shows a workout the moment it is
 * finished, with or without a connection. What each one paid is asked for separately, because XP
 * is not training's to know.
 */
export function useSessions() {
  const { finished } = useTraining();
  const history = useWorkoutHistory();

  const waiting: SessionLine[] = [...finished]
    .reverse()
    .map((workout) => ({ ...summarise(workout), waiting: true }));
  const onThePhone = new Set(waiting.map((session) => session.id));
  const known = (history.data?.pages ?? [])
    .flatMap((page) => page.items)
    .filter((session) => !onThePhone.has(session.id));
  const paid = useWorkoutXp(known.map((session) => session.id));
  const stored: SessionLine[] = known.map((session) => {
    const xp = paid.get(session.id);
    return {
      ...session,
      waiting: false,
      ...(xp?.heldXp !== undefined ? { held: true } : { xp: xp?.xp }),
    };
  });

  return { sessions: [...waiting, ...stored], history };
}
