import { useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';

import { BADGES, QUESTS } from './keys';

/**
 * What the app asks the backend about quests and badges. Progress is counted by the backend from
 * the workouts that count: the app shows what it is told and never counts itself. The answers are
 * also kept on the phone (see `api/persistence.ts`), so today's quests are there without a
 * connection.
 */

export type QuestBoard = components['schemas']['QuestBoard'];
export type Quest = components['schemas']['Quest'];
export type QuestSubmission = components['schemas']['QuestSubmission'];
export type Badge = components['schemas']['Badge'];
export type Metric = Badge['metric'];

const BOARD = [...QUESTS, 'board'] as const;

/**
 * The player's quests and streak. Asked for again whenever a screen shows them: a reviewer may
 * have decided about a video, and a day's quests change at midnight.
 */
export function useQuests() {
  return useQuery({
    queryKey: BOARD,
    queryFn: async () => unwrap(await api.GET('/api/v1/quests')),
  });
}

/** Every badge, with the tier the player holds and how far the next one is. */
export function useBadges() {
  return useQuery({
    queryKey: [...BADGES, 'mine'],
    queryFn: async () => unwrap(await api.GET('/api/v1/badges')),
  });
}

/**
 * Claims the reward of a quest that is done and returns the quest as it stands after. The XP
 * itself is paid a moment later, so the caller refreshes the levels (`refreshProgressionSoon`).
 */
export async function claimQuest(quest: Quest): Promise<Quest> {
  return unwrap(
    await api.PUT('/api/v1/quests/{questId}/claim', {
      params: { path: { questId: quest.id }, query: { period: quest.period } },
    })
  );
}

/**
 * Hands in a video as proof of a skill quest, under an id the phone chose (UUIDv7), so sending it
 * again hands in nothing new. Returns the quest with the submission on it.
 */
export async function submitQuestVideo(
  questId: string,
  submissionId: string,
  videoId: string
): Promise<Quest> {
  return unwrap(
    await api.PUT('/api/v1/quests/{questId}/submissions/{submissionId}', {
      params: { path: { questId, submissionId } },
      body: { videoId },
    })
  );
}

/** Asks for the quests again, after something the player did changed them. */
export function refreshQuests(): Promise<void> {
  return queryClient.invalidateQueries({ queryKey: QUESTS });
}
