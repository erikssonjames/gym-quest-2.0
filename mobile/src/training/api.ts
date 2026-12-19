import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  type InfiniteData,
} from '@tanstack/react-query';

import { api } from '@/api/client';
import { isTransient, unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { refreshProgressionSoon } from '@/progression/api';

import { byName, withPlanChanges, type ListedPlan } from './plans';
import { forgetPlan, getTraining, keepPlan, keepPlanDeleted, useTraining } from './store';
import {
  groupByExercise,
  type Exercise,
  type PlanExercise,
  type SetValues,
  type WorkoutPlan,
  type WorkoutSummary,
} from './workout';

/**
 * What training asks the backend for. The answers are also kept on the phone (see
 * `api/persistence.ts`), so the catalog, the plans and the history are there without a connection.
 * Workouts being logged do not go through here: `store.ts` holds them and `sync.ts` sends them.
 * A plan that cannot be saved or deleted because the backend cannot be reached goes the same way.
 */

const EXERCISES = ['exercises'] as const;
const PLANS = ['workout-plans'] as const;
const HISTORY = ['workouts', 'history'] as const;
const LAST_SETS = ['workouts', 'last-sets'] as const;

/** The exercise catalog, by name. It changes rarely, so it is asked for at most once an hour. */
export function useExercises() {
  return useQuery({
    queryKey: EXERCISES,
    queryFn: async () => unwrap(await api.GET('/api/v1/exercises')),
    staleTime: 60 * 60 * 1000,
  });
}

/** Looks an exercise up by id. Empty until the catalog has loaded. */
export function useExerciseLookup(): (exerciseId: string) => Exercise | undefined {
  const { data } = useExercises();
  const byId = new Map(data?.map((exercise) => [exercise.id, exercise]));
  return (exerciseId) => byId.get(exerciseId);
}

/**
 * The workouts the player has planned, by name: what the backend has, with what this phone has
 * still to send laid over it. Without an answer from the backend there is still what the phone
 * holds itself, so `data` can be there while `isError` is true.
 */
export function usePlans(): {
  data: ListedPlan[] | undefined;
  error: Error | null;
  isError: boolean;
  isPending: boolean;
  refetch: () => void;
} {
  const { plans: changes } = useTraining();
  const query = useQuery({
    queryKey: PLANS,
    queryFn: async () => unwrap(await api.GET('/api/v1/workout-plans')),
  });
  const data =
    query.data || changes.length > 0 ? withPlanChanges(query.data ?? [], changes) : undefined;
  return {
    data,
    error: query.error,
    isError: query.isError,
    isPending: query.isPending && data === undefined,
    refetch: () => query.refetch(),
  };
}

/** Whether a change to this plan is still on its way to the backend. */
function hasWaitingChange(planId: string): boolean {
  return getTraining().plans.some((change) => change.id === planId);
}

/**
 * Creates a plan or replaces it. The id is made on the phone, so sending it twice is harmless.
 *
 * With a connection the backend answers at once, and what it refuses is shown in the editor.
 * Without one the plan is kept on the phone and sent later (`sync.ts`), and saving succeeds all
 * the same: `waiting` in the answer says so. A plan with an earlier change still on its way goes
 * the same way whatever the connection, so that the two cannot overtake each other.
 */
export function useSavePlan() {
  return useMutation({
    mutationFn: async (plan: {
      id: string;
      name: string;
      exercises: PlanExercise[];
    }): Promise<ListedPlan> => {
      const kept = (): ListedPlan => {
        const local = { ...plan, updatedAt: new Date().toISOString() };
        keepPlan(local);
        return { ...local, waiting: true };
      };
      if (hasWaitingChange(plan.id)) {
        return kept();
      }
      try {
        const saved = unwrap(
          await api.PUT('/api/v1/workout-plans/{planId}', {
            params: { path: { planId: plan.id } },
            body: { name: plan.name, exercises: plan.exercises },
          })
        );
        queryClient.setQueryData<WorkoutPlan[]>(PLANS, (plans = []) =>
          [...plans.filter((known) => known.id !== saved.id), saved].sort(byName)
        );
        return saved;
      } catch (error) {
        if (!isTransient(error)) {
          throw error;
        }
        return kept();
      }
    },
  });
}

/** Deletes a plan. Without a connection the deletion is kept on the phone and sent later, like a save. */
export function useDeletePlan() {
  return useMutation({
    mutationFn: async (planId: string): Promise<void> => {
      if (hasWaitingChange(planId)) {
        keepPlanDeleted(planId);
        return;
      }
      try {
        unwrap(await api.DELETE('/api/v1/workout-plans/{planId}', { params: { path: { planId } } }));
        queryClient.setQueryData<WorkoutPlan[]>(PLANS, (plans = []) =>
          plans.filter((plan) => plan.id !== planId)
        );
      } catch (error) {
        if (!isTransient(error)) {
          throw error;
        }
        keepPlanDeleted(planId);
      }
    },
  });
}

/** Gives up a change to a plan that the backend refused, and shows the backend's copy again. */
export function discardPlanChange(planId: string): void {
  forgetPlan(planId);
  queryClient.invalidateQueries({ queryKey: PLANS });
}

/** Finished workouts as the backend has them, newest first, a page at a time. */
export function useWorkoutHistory() {
  return useInfiniteQuery({
    queryKey: HISTORY,
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/workouts', {
          params: { query: pageParam ? { cursor: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.nextCursor,
  });
}

/**
 * Looks up the sets an exercise was done with the last time, in their order. Empty for one that was
 * never done, and until the backend has answered once. A workout this phone has finished and not
 * got through yet is the last time already.
 */
export function useLastSets(): (exerciseId: string) => SetValues[] {
  const { finished } = useTraining();
  const { data } = useQuery({
    queryKey: LAST_SETS,
    queryFn: async () => unwrap(await api.GET('/api/v1/workouts/last-sets')),
  });
  const byExercise = new Map<string, SetValues[]>(data?.map(({ exerciseId, sets }) => [exerciseId, sets]));
  for (const { exerciseId, sets } of finished.flatMap((workout) => groupByExercise(workout.sets))) {
    byExercise.set(exerciseId, sets);
  }
  return (exerciseId) => byExercise.get(exerciseId) ?? [];
}

/** One workout with its sets, as the backend has it. */
export function useWorkout(workoutId: string, enabled: boolean) {
  return useQuery({
    queryKey: ['workouts', 'detail', workoutId],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/workouts/{workoutId}', { params: { path: { workoutId } } })),
    enabled,
  });
}

type HistoryPage = { items: WorkoutSummary[]; nextCursor?: string };

/**
 * Deletes a finished workout from the history. It is no longer the phone's own, so this is an
 * ordinary request and needs a connection. The backend takes back the XP the workout paid.
 */
export function useDeleteWorkout() {
  return useMutation({
    mutationFn: async (workoutId: string) =>
      unwrap(await api.DELETE('/api/v1/workouts/{workoutId}', { params: { path: { workoutId } } })),
    onSuccess: (_, workoutId) => {
      // Gone from the lists at once; the pages are then fetched again to close the gap.
      queryClient.setQueryData<InfiniteData<HistoryPage>>(HISTORY, (history) =>
        history && {
          ...history,
          pages: history.pages.map((page) => ({
            ...page,
            items: page.items.filter((workout) => workout.id !== workoutId),
          })),
        }
      );
      queryClient.invalidateQueries({ queryKey: HISTORY });
      queryClient.invalidateQueries({ queryKey: LAST_SETS });
      refreshProgressionSoon();
    },
  });
}
