import { AppState } from 'react-native';

import { api } from '@/api/client';
import { ApiError, describeError, isTransient, unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { refreshProgressionSoon } from '@/progression/api';

import {
  confirmActive,
  confirmDiscarded,
  confirmFinished,
  confirmPlan,
  getTraining,
  loadTraining,
  refuseFinished,
  refusePlan,
  subscribeToTraining,
  unloadTraining,
} from './store';
import { toRequest, type LocalWorkout, type WorkoutPlan } from './workout';

/**
 * Sends what the phone holds to the backend: discards first, then finished workouts, then the one
 * being logged, then the changes to planned workouts. A workout always goes as a whole, and so
 * does a plan, so only the latest state matters and nothing has to be replayed in order. Every
 * request can be repeated, which is what makes "try again later" safe. Runs after each change,
 * when the app comes to the front, and every RETRY_MS while something is still waiting.
 */

const RETRY_MS = 15_000;

/** How the backend is reached. Tests put their own in. */
export type Remote = {
  save(workout: LocalWorkout): Promise<void>;
  discard(workoutId: string): Promise<void>;
  savePlan(plan: WorkoutPlan): Promise<void>;
  deletePlan(planId: string): Promise<void>;
};

const backend: Remote = {
  async save(workout) {
    const stored = unwrap(
      await api.PUT('/api/v1/workouts/{workoutId}', {
        params: { path: { workoutId: workout.id } },
        body: toRequest(workout),
      })
    );
    if (stored.finishedAt) {
      // Have the history show the backend's copy before the phone lets go of its own.
      queryClient.setQueryData(['workouts', 'detail', workout.id], stored);
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['workouts', 'history'] }),
        queryClient.invalidateQueries({ queryKey: ['workouts', 'last-sets'] }),
      ]);
      // The backend pays the workout a moment from now.
      refreshProgressionSoon();
    }
  },
  async discard(workoutId) {
    unwrap(
      await api.DELETE('/api/v1/workouts/{workoutId}', { params: { path: { workoutId } } })
    );
  },
  async savePlan(plan) {
    unwrap(
      await api.PUT('/api/v1/workout-plans/{planId}', {
        params: { path: { planId: plan.id } },
        body: { name: plan.name, exercises: plan.exercises },
      })
    );
    // Have the list show the backend's copies before the phone lets go of its own.
    await queryClient.invalidateQueries({ queryKey: ['workout-plans'] });
  },
  async deletePlan(planId) {
    unwrap(
      await api.DELETE('/api/v1/workout-plans/{planId}', { params: { path: { planId } } })
    );
    await queryClient.invalidateQueries({ queryKey: ['workout-plans'] });
  },
};

/** Not now, but maybe later: no answer, a backend error, or a session that has to be renewed first. */
function worthRetrying(error: unknown): boolean {
  return isTransient(error) || (error instanceof ApiError && error.status === 401);
}

/**
 * A set that the backend refuses for being beyond what its exercise allows was logged against a
 * catalog older than that bound. The catalog is fetched again, so the next set is checked on the
 * phone before it is logged.
 */
function refreshCatalogAfter(error: unknown): void {
  if (error instanceof ApiError && error.code === 'out_of_bounds') {
    queryClient.invalidateQueries({ queryKey: ['exercises'] });
  }
}

/**
 * One pass over everything that is waiting. Returns true when something is left for a later try.
 * A refusal that will not change (4xx) is not retried: a finished workout then carries the problem
 * for its screen to show.
 */
export async function pushPending(remote: Remote): Promise<boolean> {
  try {
    for (const id of [...getTraining().discarded]) {
      try {
        await remote.discard(id);
      } catch (error) {
        if (worthRetrying(error)) {
          throw error;
        }
        // The backend refused, and will refuse again. Nothing more to do from here.
      }
      confirmDiscarded(id);
    }

    for (const workout of [...getTraining().finished]) {
      if (workout.problem) {
        continue;
      }
      try {
        await remote.save(workout);
        confirmFinished(workout.id);
      } catch (error) {
        if (worthRetrying(error)) {
          throw error;
        }
        refreshCatalogAfter(error);
        refuseFinished(workout.id, describeError(error));
      }
    }

    const { active, activeDirty } = getTraining();
    if (active && activeDirty) {
      try {
        await remote.save(active);
      } catch (error) {
        if (worthRetrying(error)) {
          throw error;
        }
        // Refused as it stands. The next change is sent again; finishing brings the reason up.
        refreshCatalogAfter(error);
      }
      confirmActive(active);
    }

    for (const change of [...getTraining().plans]) {
      if (change.problem) {
        continue;
      }
      try {
        await (change.plan ? remote.savePlan(change.plan) : remote.deletePlan(change.id));
        confirmPlan(change);
      } catch (error) {
        if (worthRetrying(error)) {
          throw error;
        }
        refusePlan(change, describeError(error));
      }
    }
    return false;
  } catch {
    return true;
  }
}

function hasPending(): boolean {
  const { active, activeDirty, finished, discarded, plans } = getTraining();
  return (
    Boolean(active && activeDirty) ||
    discarded.length > 0 ||
    finished.some((workout) => !workout.problem) ||
    plans.some((change) => !change.problem)
  );
}

let running = false;
let again = false;
let timer: ReturnType<typeof setTimeout> | undefined;
let stopped = true;

async function run(): Promise<void> {
  if (stopped) {
    return;
  }
  if (running) {
    again = true;
    return;
  }
  running = true;
  clearTimeout(timer);
  try {
    let left: boolean;
    do {
      again = false;
      left = await pushPending(backend);
    } while (again && !stopped);
    if (left && !stopped) {
      timer = setTimeout(run, RETRY_MS);
    }
  } finally {
    running = false;
  }
}

/**
 * Loads what the user left on this phone and keeps it in step with the backend until the returned
 * function is called (at sign-out).
 */
export function startTrainingSync(userId: string): () => void {
  stopped = false;
  const unsubscribe = subscribeToTraining(() => {
    if (hasPending()) {
      run();
    }
  });
  const appState = AppState.addEventListener('change', (status) => {
    if (status === 'active' && hasPending()) {
      run();
    }
  });
  loadTraining(userId);

  return () => {
    stopped = true;
    clearTimeout(timer);
    unsubscribe();
    appState.remove();
    unloadTraining();
  };
}
