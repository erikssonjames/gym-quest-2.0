import { useMutation, useQuery } from '@tanstack/react-query';
import { useRef } from 'react';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';
import { newId } from '@/lib/ids';

export type CoachState = components['schemas']['CoachState'];
export type WorkoutDraft = components['schemas']['WorkoutDraft'];
export type WorkoutRequest = components['schemas']['BuildWorkoutRequest'];
export type ProposedWorkout = components['schemas']['ProposedWorkout'];
export type Goal = WorkoutRequest['goal'];

const COACH = ['coach'] as const;
const draftKey = (id: string) => ['coach-draft', id] as const;

const DRAFT_EVERY_MS = 2000;

/**
 * Whether the player can have a workout built with AI: whether it is offered at all, whether they
 * agreed to it, and how many tries are left. All of it is the backend's to say.
 */
export function useCoach() {
  return useQuery({
    queryKey: COACH,
    queryFn: async () => unwrap(await api.GET('/api/v1/coach')),
  });
}

/** Agrees to the request, and what was trained lately, being sent to the AI. */
export function useAgreeToAi() {
  return useMutation({
    mutationFn: async () => unwrap(await api.PUT('/api/v1/coach/consent')),
    onSuccess: (state) => queryClient.setQueryData(COACH, state),
  });
}

/** Takes that back. The backend removes what was asked and proposed. */
export function useWithdrawFromAi() {
  return useMutation({
    mutationFn: async () => unwrap(await api.DELETE('/api/v1/coach/consent')),
    onSuccess: (state) => {
      queryClient.setQueryData(COACH, state);
      queryClient.removeQueries({ queryKey: ['coach-draft'] });
    },
  });
}

/**
 * Asks for a workout. The answer is a draft that is still being built; `useWorkoutDraft` waits for
 * it. A request that got no answer is sent again under the same id, so that it uses one try.
 */
export function useBuildWorkout() {
  const unanswered = useRef<{ body: string; id: string } | null>(null);
  return useMutation({
    mutationFn: async (request: WorkoutRequest) => {
      const body = JSON.stringify(request);
      if (unanswered.current?.body !== body) {
        unanswered.current = { body, id: newId() };
      }
      const { id } = unanswered.current;
      return unwrap(
        await api.PUT('/api/v1/coach/drafts/{id}', { params: { path: { id } }, body: request })
      );
    },
    onSuccess: (draft) => {
      unanswered.current = null;
      queryClient.setQueryData(draftKey(draft.id), draft);
    },
    // Refused or not, the tries or the agreement may not be what the screen thought.
    onSettled: () => queryClient.invalidateQueries({ queryKey: COACH }),
  });
}

/** One draft, asked for every two seconds until the AI is done with it. */
export function useWorkoutDraft(id: string) {
  return useQuery({
    queryKey: draftKey(id),
    queryFn: async () => {
      const draft = unwrap(
        await api.GET('/api/v1/coach/drafts/{id}', { params: { path: { id } } })
      );
      if (draft.status !== 'WORKING') {
        // A failed one gives its try back.
        void queryClient.invalidateQueries({ queryKey: COACH });
      }
      return draft;
    },
    refetchInterval: (query) => (query.state.data?.status === 'WORKING' ? DRAFT_EVERY_MS : false),
  });
}
