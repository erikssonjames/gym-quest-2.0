import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  type InfiniteData,
} from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import { refreshProgressionSoon } from '@/progression/api';

import type { Exercise, PlanExercise, WorkoutPlan, WorkoutSummary } from './workout';

/**
 * What training asks the backend for. The answers are also kept on the phone (see
 * `api/persistence.ts`), so the catalog, the plans and the history are there without a connection.
 * Workouts being logged do not go through here: `store.ts` holds them and `sync.ts` sends them.
 */

const EXERCISES = ['exercises'] as const;
const PLANS = ['workout-plans'] as const;
const HISTORY = ['workouts', 'history'] as const;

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

/** The workouts the player has planned, by name. */
export function usePlans() {
  return useQuery({
    queryKey: PLANS,
    queryFn: async () => unwrap(await api.GET('/api/v1/workout-plans')),
  });
}

function byName(a: WorkoutPlan, b: WorkoutPlan): number {
  return a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }) || a.id.localeCompare(b.id);
}

/** Creates a plan or replaces it. The id is made on the phone, so sending it twice is harmless. */
export function useSavePlan() {
  return useMutation({
    mutationFn: async (plan: { id: string; name: string; exercises: PlanExercise[] }) =>
      unwrap(
        await api.PUT('/api/v1/workout-plans/{planId}', {
          params: { path: { planId: plan.id } },
          body: { name: plan.name, exercises: plan.exercises },
        })
      ),
    onSuccess: (saved) => {
      queryClient.setQueryData<WorkoutPlan[]>(PLANS, (plans = []) =>
        [...plans.filter((plan) => plan.id !== saved.id), saved].sort(byName)
      );
    },
  });
}

export function useDeletePlan() {
  return useMutation({
    mutationFn: async (planId: string) =>
      unwrap(await api.DELETE('/api/v1/workout-plans/{planId}', { params: { path: { planId } } })),
    onSuccess: (_, planId) => {
      queryClient.setQueryData<WorkoutPlan[]>(PLANS, (plans = []) =>
        plans.filter((plan) => plan.id !== planId)
      );
    },
  });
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
      refreshProgressionSoon();
    },
  });
}
