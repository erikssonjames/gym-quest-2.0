import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { api } from '@/api/client';
import { unwrap } from '@/api/errors';
import { queryClient } from '@/api/query-client';
import type { components } from '@/api/schema';
import type { Span } from '@/lib/days';

import { LEADERBOARDS, RECORDS } from './keys';

/**
 * What the app asks the backend about records and leaderboards. A personal record is worked out by
 * the backend from the workouts that count, and a ranking from the sets a reviewer has accepted:
 * the app shows what it is told and never works one out itself. The personal records are also kept
 * on the phone (see `api/persistence.ts`), so they are there without a connection.
 */

export type ExerciseRecords = components['schemas']['ExerciseRecords'];
export type PersonalRecord = components['schemas']['PersonalRecord'];
export type ExerciseHistory = components['schemas']['ExerciseHistory'];
export type HistorySession = components['schemas']['HistorySession'];
export type EarlierSession = components['schemas']['EarlierSession'];
export type TrainingAnalysis = components['schemas']['TrainingAnalysis'];
export type ExerciseAnalysis = components['schemas']['ExerciseAnalysis'];
export type AnalysisFigure = components['schemas']['AnalysisFigure'];
export type AnalysedSession = components['schemas']['AnalysedSession'];
export type ExerciseFrequency = components['schemas']['ExerciseFrequency'];
export type ExerciseTrend = components['schemas']['ExerciseTrend'];
export type ExercisePlateau = components['schemas']['ExercisePlateau'];
export type RecordStep = components['schemas']['RecordStep'];
export type MuscleAnalysis = components['schemas']['MuscleAnalysis'];
export type MuscleSets = components['schemas']['MuscleSets'];
export type Muscle = MuscleAnalysis['muscle'];
export type WorkoutRecord = components['schemas']['WorkoutRecord'];
export type Measure = PersonalRecord['measure'];
export type LeaderboardOverview = components['schemas']['LeaderboardOverview'];
export type LeaderboardSummary = components['schemas']['LeaderboardSummary'];
export type Leaderboard = components['schemas']['Leaderboard'];
export type LeaderboardEntry = components['schemas']['LeaderboardEntry'];
export type RecordSubmission = components['schemas']['RecordSubmission'];
export type Division = LeaderboardOverview['division'];

const OVERVIEW = [...LEADERBOARDS, 'overview'] as const;

/** The player's personal records, by exercise, the one with the latest record first. */
export function useRecords() {
  return useQuery({
    queryKey: [...RECORDS, 'mine'],
    queryFn: async () => unwrap(await api.GET('/api/v1/records')),
  });
}

/**
 * How one exercise has developed, session by session. Everybody may ask. With HeroWeight Plus the
 * answer has all of it, without Plus the last months and only a list of what is older
 * (`chartsFrom`), so an answer from before Plus began or ended is not the one to show now.
 *
 * @param plus whether the player has Plus; undefined while the app does not know yet
 */
export function useExerciseHistory(exerciseId: string, plus: boolean | undefined) {
  return useQuery({
    queryKey: [...RECORDS, 'history', exerciseId, plus ? 'all' : 'recent'],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/records/exercises/{exerciseId}/history', {
          params: { path: { exerciseId } },
        })
      ),
    enabled: plus !== undefined,
  });
}

/** The days an analysis is about, and the ones they are compared with: as many before them, unless others are picked. */
export type Compare = { period: Span; baseline?: Span };

const asQuery = ({ period, baseline }: Compare) => ({
  ...period,
  ...(baseline && { baselineFrom: baseline.from, baselineTo: baseline.to }),
});

/**
 * What all of the training in a period comes to. A part of HeroWeight Plus, like the two below it:
 * only asked for by somebody who has it, and refused to the rest (`membership_required`). Picking
 * other days leaves the numbers there until the new ones are in.
 */
export function useTrainingAnalysis(compare: Compare, enabled: boolean) {
  return useQuery({
    queryKey: [...RECORDS, 'analysis', 'training', compare],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/records/analysis', { params: { query: asQuery(compare) } })
      ),
    enabled,
    placeholderData: keepPreviousData,
  });
}

/** One exercise in a period: its numbers, which way it goes, and when each record was set. */
export function useExerciseAnalysis(exerciseId: string, compare: Compare, enabled: boolean) {
  return useQuery({
    queryKey: [...RECORDS, 'analysis', 'exercise', exerciseId, compare],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/records/exercises/{exerciseId}/analysis', {
          params: { path: { exerciseId }, query: asQuery(compare) },
        })
      ),
    enabled,
    placeholderData: keepPreviousData,
  });
}

/** Every set of a period that trained one muscle. */
export function useMuscleSets(muscle: Muscle, period: Span, enabled: boolean) {
  return useQuery({
    queryKey: [...RECORDS, 'analysis', 'muscle', muscle, period],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/records/analysis/muscles/{muscle}', {
          params: { path: { muscle }, query: period },
        })
      ),
    enabled,
  });
}

/**
 * The personal records a finished workout set. Empty for a while after the workout was sent: the
 * backend takes it in a moment later, and `refreshProgressionSoon` asks again then.
 */
export function useWorkoutRecords(workoutId: string, enabled: boolean) {
  return useQuery({
    queryKey: [...RECORDS, 'workouts', workoutId],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/records/workouts/{workoutId}', { params: { path: { workoutId } } })
      ),
    enabled,
  });
}

/**
 * Every leaderboard, with where the player stands on each. Asked for again whenever a screen shows
 * it: a reviewer may have decided about a video.
 */
export function useLeaderboards() {
  return useQuery({
    queryKey: OVERVIEW,
    queryFn: async () => unwrap(await api.GET('/api/v1/leaderboards')),
  });
}

/** One leaderboard in one division: its first places and the reader's own. */
export function useLeaderboard(boardId: string, division: Division) {
  return useQuery({
    queryKey: [...LEADERBOARDS, 'board', boardId, division],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/leaderboards/{boardId}', {
          params: { path: { boardId }, query: { division } },
        })
      ),
    // Changing the division shows the other board's places only once they are in.
    placeholderData: (previous: Leaderboard | undefined) =>
      previous?.board.id === boardId ? previous : undefined,
  });
}

/**
 * Where the video of a set on a leaderboard can be watched. Anybody who reads the board may ask.
 * The address works for a few minutes, so it is asked for when the screen opens and not kept.
 */
export function useRecordVideo(boardId: string, submissionId: string) {
  return useQuery({
    queryKey: [...LEADERBOARDS, 'video', boardId, submissionId],
    queryFn: async () =>
      unwrap(
        await api.GET('/api/v1/leaderboards/{boardId}/submissions/{submissionId}/video', {
          params: { path: { boardId, submissionId } },
        })
      ),
    staleTime: 0,
    gcTime: 0,
  });
}

/** Says where the player competes. Every ranking is asked for again, since they may be on other boards now. */
export async function chooseDivision(division: Division): Promise<LeaderboardOverview> {
  const overview = unwrap(await api.PUT('/api/v1/leaderboards/division', { body: { division } }));
  queryClient.setQueryData(OVERVIEW, overview);
  await queryClient.invalidateQueries({ queryKey: LEADERBOARDS });
  return overview;
}

/**
 * Hands in a video of the best set of one workout, to put the set on a leaderboard, under an id
 * the phone chose (UUIDv7), so sending it again hands in nothing new.
 */
export async function submitRecordVideo(
  boardId: string,
  submissionId: string,
  workoutId: string,
  videoId: string
): Promise<LeaderboardSummary> {
  return unwrap(
    await api.PUT('/api/v1/leaderboards/{boardId}/submissions/{submissionId}', {
      params: { path: { boardId, submissionId } },
      body: { workoutId, videoId },
    })
  );
}

/** Asks for the leaderboards again, after something the player did changed them. */
export function refreshLeaderboards(): Promise<void> {
  return queryClient.invalidateQueries({ queryKey: LEADERBOARDS });
}
