import { useInfiniteQuery, useMutation, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';
import { refreshProgressionSoon } from '@/progression/api';

/**
 * What the app asks the backend about moderation. For a player: the sanctions on their own account
 * and their appeal against each. For admins: the review queue, where held XP and appeals wait, and
 * what they need to sanction a player. The backend decides all of it; the app shows the sentences
 * it is sent.
 */

export type Review = components['schemas']['Review'];
export type DecidedReview = components['schemas']['DecidedReview'];
export type Sanction = components['schemas']['Sanction'];
export type SanctionKind = Sanction['kind'];
export type Appeal = components['schemas']['Appeal'];
export type Player = components['schemas']['Player'];
export type PlayerRecord = components['schemas']['PlayerRecord'];
export type AssessedWorkout = components['schemas']['AssessedWorkout'];

/** The player's own sanctions. Kept on the phone, so a banned account can read why without a connection. */
export const SANCTIONS = ['sanctions'] as const;

/** Everything an admin asks about. Never kept on the phone. */
const MODERATION = ['moderation'] as const;
const REVIEWS = [...MODERATION, 'reviews'] as const;
const playerKey = (userId: string) => [...MODERATION, 'players', userId] as const;

/** What was done about the signed-in player, the latest first. Empty for nearly everyone. */
export function useSanctions() {
  return useQuery({
    queryKey: SANCTIONS,
    queryFn: async () => unwrap(await api.GET('/api/v1/sanctions')),
  });
}

/** The player's one appeal against a sanction. */
export function useAppeal() {
  return useMutation({
    mutationFn: async (appeal: { sanctionId: string; text: string }) =>
      unwrap(
        await api.PUT('/api/v1/sanctions/{sanctionId}/appeal', {
          params: { path: { sanctionId: appeal.sanctionId } },
          body: { text: appeal.text },
        })
      ),
    onSuccess: (sanction) => {
      queryClient.setQueryData<Sanction[]>(SANCTIONS, (sanctions = []) =>
        sanctions.map((known) => (known.id === sanction.id ? sanction : known))
      );
    },
    // Appealed from another phone, or lifted meanwhile: what is on screen is out of date.
    onError: () => queryClient.invalidateQueries({ queryKey: SANCTIONS }),
  });
}

/** For admins: everything that waits for a decision, the one that has waited longest first. */
export function useReviews() {
  return useQuery({
    queryKey: REVIEWS,
    queryFn: async () => unwrap(await api.GET('/api/v1/admin/reviews')),
  });
}

/** For admins: what reviewers decided, the latest decision first, a stretch at a time. */
export function useDecidedReviews() {
  return useInfiniteQuery({
    queryKey: [...REVIEWS, 'decided'],
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET('/api/v1/admin/reviews/decided', {
          params: { query: pageParam ? { before: pageParam } : {} },
        })
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.next,
  });
}

/** For admins: decides a review. Either way it leaves the queue. */
export function useDecideReview() {
  return useMutation({
    mutationFn: async (decision: { reviewId: string; approved: boolean; note?: string }) =>
      unwrap(
        await api.PUT('/api/v1/admin/reviews/{reviewId}/decision', {
          params: { path: { reviewId: decision.reviewId } },
          body: { approved: decision.approved, note: decision.note || undefined },
        })
      ),
    onSuccess: (_, decision) => {
      queryClient.setQueryData<Review[]>(REVIEWS, (reviews = []) =>
        reviews.filter((review) => review.id !== decision.reviewId)
      );
      // It is the latest decision now.
      queryClient.invalidateQueries({ queryKey: [...REVIEWS, 'decided'] });
      // A granted appeal lifts a sanction, which shows on its player's page.
      queryClient.invalidateQueries({ queryKey: [...MODERATION, 'players'] });
      // The reviewer may be deciding about their own account, while trying things out.
      queryClient.invalidateQueries({ queryKey: SANCTIONS });
      refreshProgressionSoon();
    },
    // Somebody else decided it first, or the thing went away: the list is out of date.
    onError: () => queryClient.invalidateQueries({ queryKey: REVIEWS }),
  });
}

/** For admins: the players whose username starts like this. Nothing is asked for an empty search. */
export function useFindPlayers(username: string) {
  return useQuery({
    queryKey: [...MODERATION, 'find', username],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/admin/users', { params: { query: { username } } })),
    enabled: username.length > 0,
    placeholderData: (previous: Player[] | undefined) => previous,
  });
}

/** For admins: one player's account. */
export function usePlayer(userId: string) {
  return useQuery({
    queryKey: [...playerKey(userId), 'account'],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/admin/users/{userId}', { params: { path: { userId } } })),
  });
}

/** For admins: a player's trust score and their latest sessions with what was noted about each. */
export function usePlayerRecord(userId: string) {
  return useQuery({
    queryKey: [...playerKey(userId), 'record'],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/admin/integrity/players/{userId}', { params: { path: { userId } } })
      ),
  });
}

/** For admins: everything that was ever done about a player, the latest first. */
export function usePlayerSanctions(userId: string) {
  return useQuery({
    queryKey: [...playerKey(userId), 'sanctions'],
    queryFn: async () =>
      unwrap(await api.GET('/api/v1/admin/sanctions', { params: { query: { userId } } })),
  });
}

/** What a sanction does reaches the other modules a moment after the answer. */
function refreshPlayerSoon(userId: string): void {
  queryClient.invalidateQueries({ queryKey: playerKey(userId) });
  setTimeout(() => queryClient.invalidateQueries({ queryKey: playerKey(userId) }), 1500);
}

/** For admins: sanctions a player. The phone names the sanction, so a repeated request imposes one. */
export function useImposeSanction() {
  return useMutation({
    mutationFn: async (sanction: {
      id: string;
      userId: string;
      kind: SanctionKind;
      workoutId?: string;
      reason: string;
    }) =>
      unwrap(
        await api.PUT('/api/v1/admin/sanctions/{sanctionId}', {
          params: { path: { sanctionId: sanction.id } },
          body: {
            userId: sanction.userId,
            kind: sanction.kind,
            workoutId: sanction.workoutId,
            reason: sanction.reason,
          },
        })
      ),
    onSettled: (_, __, sanction) => refreshPlayerSoon(sanction.userId),
  });
}

/**
 * For admins: starts the deletion of somebody's account, for a person who asked by email. With
 * `immediately` there is no grace period: for an account that should not exist.
 */
export function useDeleteUserAccount() {
  return useMutation({
    mutationFn: async (input: { userId: string; immediately: boolean }) =>
      unwrap(
        await api.POST('/api/v1/admin/users/{userId}/deletion', {
          params: { path: { userId: input.userId } },
          body: { immediately: input.immediately },
        })
      ),
  });
}

/** For admins: takes down a profile picture that breaks the terms. Its player is told. */
export function useTakeDownPicture() {
  return useMutation({
    mutationFn: async (userId: string) =>
      unwrap(
        await api.DELETE('/api/v1/admin/users/{userId}/picture', { params: { path: { userId } } })
      ),
    onSettled: (_, __, userId) => refreshPlayerSoon(userId),
  });
}

/** For admins: lifts a sanction. An appeal that waits for it counts as granted. */
export function useLiftSanction() {
  return useMutation({
    mutationFn: async (lifting: { sanctionId: string; userId: string; note?: string }) =>
      unwrap(
        await api.PUT('/api/v1/admin/sanctions/{sanctionId}/lifting', {
          params: { path: { sanctionId: lifting.sanctionId } },
          body: { note: lifting.note || undefined },
        })
      ),
    onSettled: (_, __, lifting) => {
      refreshPlayerSoon(lifting.userId);
      queryClient.invalidateQueries({ queryKey: REVIEWS });
    },
  });
}
