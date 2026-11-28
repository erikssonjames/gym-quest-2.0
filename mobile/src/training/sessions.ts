import { useWorkoutHistory } from './api';
import { useTraining } from './store';
import { summarise, type WorkoutSummary } from './workout';

/** A finished workout in a list. `waiting` ones are on this phone only, so far. */
export type SessionLine = WorkoutSummary & { waiting: boolean };

/**
 * The finished workouts to list, newest first: the ones this phone has not got through to the
 * backend yet, then the backend's history. A list therefore shows a workout the moment it is
 * finished, with or without a connection.
 */
export function useSessions() {
  const { finished } = useTraining();
  const history = useWorkoutHistory();

  const waiting: SessionLine[] = [...finished]
    .reverse()
    .map((workout) => ({ ...summarise(workout), waiting: true }));
  const onThePhone = new Set(waiting.map((session) => session.id));
  const stored: SessionLine[] = (history.data?.pages ?? [])
    .flatMap((page) => page.items)
    .filter((session) => !onThePhone.has(session.id))
    .map((session) => ({ ...session, waiting: false }));

  return { sessions: [...waiting, ...stored], history };
}
