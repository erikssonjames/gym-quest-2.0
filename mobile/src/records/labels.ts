import {
  formatCount,
  formatDay,
  formatDuration,
  formatWeight,
  joinMeta,
} from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type {
  Division,
  ExerciseRecords,
  LeaderboardEntry,
  LeaderboardSummary,
  Measure,
  PersonalRecord,
  WorkoutRecord,
} from './api';

/**
 * How records and leaderboards read in the app. The backend says what a record is of and how much
 * it is; here that becomes a name, an amount with its unit, and the plain values the game
 * components take.
 */

type Kind = ExerciseRecords['kind'];

/** A set as the backend describes it wherever it names one: a record, an entry, a submission. */
type LoggedSet = { reps?: number; weightKg?: number; seconds?: number };

/** What a record row needs: the props of `RecordRow`, without the link. */
export type RecordView = {
  icon: IconName;
  title: string;
  detail?: string;
  amount: string;
};

/** What a leaderboard row needs: the props of `LeaderboardRow`. */
export type EntryView = {
  rank: number;
  name: string;
  detail?: string;
  amount: string;
  me: boolean;
};

/** The divisions a leaderboard exists in, as a choice between them reads. */
export const DIVISIONS: { value: Division; label: string }[] = [
  { value: 'OPEN', label: 'Open' },
  { value: 'WOMEN', label: 'Women' },
];

const KIND_ICONS: Record<Kind, IconName> = {
  WEIGHTS: 'exerciseWeights',
  BODYWEIGHT: 'exerciseBodyweight',
  HOLD: 'exerciseHold',
};

/** The icon of an exercise, by what one set of it records. */
export function kindIcon(kind: Kind | undefined): IconName {
  return (kind && KIND_ICONS[kind]) || 'personalRecord';
}

/** What a record is of, in a few words. Added weight only makes sense to say for a bodyweight exercise. */
export function measureName(measure: Measure, kind?: Kind): string {
  switch (measure) {
    case 'WEIGHT':
      return kind === 'BODYWEIGHT' ? 'Most weight added' : 'Heaviest set';
    case 'ONE_REP_MAX':
      return 'Estimated one-rep max';
    case 'REPS':
      return 'Most reps';
    case 'SECONDS':
      return 'Longest hold';
    default:
      // Measures are the backend's; one this build has never seen still gets a name.
      return 'Record';
  }
}

/** What a leaderboard ranks by, in a few words. */
export function rankedBy(measure: Measure): string {
  switch (measure) {
    case 'REPS':
      return 'Most reps in one set';
    case 'SECONDS':
      return 'Longest hold';
    default:
      return 'Heaviest single lift';
  }
}

/** The amount of a record with its unit: `62.5 kg`, `12 reps`, `1 min 35 s`. */
export function formatAmount(measure: Measure, value: number): string {
  switch (measure) {
    case 'REPS':
      return formatCount(value, 'rep');
    case 'SECONDS':
      return formatDuration(value);
    default:
      return formatWeight(value);
  }
}

/**
 * The set an amount comes from, where the amount alone does not say it: `60 kg × 10` under an
 * estimate, `65 kg × 5` under a heaviest set, `+10 kg` next to reps or a hold done with weight.
 */
export function describeSource(measure: Measure, set: LoggedSet): string | undefined {
  if (measure === 'REPS' || measure === 'SECONDS') {
    return set.weightKg ? `+${formatWeight(set.weightKg)}` : undefined;
  }
  return set.weightKg !== undefined && set.reps !== undefined
    ? `${formatWeight(set.weightKg)} × ${set.reps}`
    : undefined;
}

/** How much a record beat the one before it: `+5 kg`, `+2 reps`, `+15 s`. */
export function improvement(record: WorkoutRecord): string {
  return `+${formatAmount(record.measure, Math.max(0, record.value - record.previous))}`;
}

/** A record a workout just set, as a row under that workout: the exercise, and what fell. */
export function brokenRecordView(record: WorkoutRecord): RecordView {
  return {
    icon: 'personalRecord',
    title: record.exerciseName,
    detail: joinMeta(measureName(record.measure, record.kind), improvement(record)),
    amount: formatAmount(record.measure, record.value),
  };
}

/**
 * A lift next to the lifter: `1.5× body weight`. The backend sends the multiple only for a lift,
 * and only when the player chose to tell what they weigh.
 */
export function timesBodyweight(record: { timesBodyweight?: number }): string | undefined {
  return record.timesBodyweight === undefined ? undefined : `${record.timesBodyweight}× body weight`;
}

/**
 * A record as a row: the player's own, or one on somebody's profile, which never sets a lift against
 * what its player weighs.
 */
type ShownRecord = Pick<PersonalRecord, 'measure' | 'value' | 'achievedAt' | 'timesBodyweight'> & LoggedSet;

/** One of a player's records of an exercise, as a row under that exercise. */
export function recordView(record: ShownRecord, kind: Kind, now: Date = new Date()): RecordView {
  return {
    icon: kindIcon(kind),
    title: measureName(record.measure, kind),
    detail: joinMeta(
      describeSource(record.measure, record),
      timesBodyweight(record),
      formatDay(record.achievedAt, now)
    ),
    amount: formatAmount(record.measure, record.value),
  };
}

/** One place of a leaderboard, as a row. A player without a name yet is listed as one. */
export function entryView(entry: LeaderboardEntry, measure: Measure, now: Date = new Date()): EntryView {
  return {
    rank: entry.rank,
    name: entry.username ?? 'A player',
    detail: joinMeta(describeSource(measure, entry), formatDay(entry.achievedAt, now)),
    amount: formatAmount(measure, entry.value),
    me: entry.me,
  };
}

/**
 * Whether the player has something to hand in for a board: a personal record that beats what they
 * are on the board with, no video waiting for a reviewer, and no sanction that leaves them out.
 */
export function canHandIn(board: LeaderboardSummary, leftOut: boolean): boolean {
  const best = board.personalBest;
  if (leftOut || !best || board.submission?.status === 'PENDING') {
    return false;
  }
  return !board.entry || best.value > board.entry.value;
}

/**
 * Where the player stands on a board, in a few words, for the list of boards. One who is left out
 * stands nowhere, so the board says what it ranks by and who leads it.
 */
export function boardStanding(board: LeaderboardSummary, leftOut: boolean): string {
  if (leftOut) {
    return rankedBy(board.measure);
  }
  if (board.submission?.status === 'PENDING') {
    return 'Waiting for a reviewer';
  }
  if (board.entry) {
    const on = `On the board with ${formatAmount(board.measure, board.entry.value)}`;
    return canHandIn(board, leftOut) ? joinMeta(on, 'you have done more since') : on;
  }
  if (board.submission?.status === 'REJECTED') {
    return 'Video turned down';
  }
  return board.personalBest
    ? `Your best: ${formatAmount(board.measure, board.personalBest.value)}`
    : rankedBy(board.measure);
}
