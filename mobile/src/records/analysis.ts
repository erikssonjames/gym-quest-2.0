import { dateOf } from '@/lib/days';
import {
  formatCount,
  formatDate,
  formatDecimal,
  formatDuration,
  formatKg,
  formatNumber,
  formatWeight,
  joinMeta,
} from '@/lib/format';

import type {
  AnalysisFigure,
  ExerciseFrequency,
  ExercisePlateau,
  ExerciseTrend,
  Measure,
  Muscle,
  MuscleAnalysis,
  RecordStep,
} from './api';
import { formatHistoryDay } from './history';
import { describeSource, formatAmount, measureName } from './labels';

/**
 * How the analysis reads in the app. Every number is the backend's, worked out from the sessions
 * that count. Here they get a name and a unit, and what is an estimate says so.
 */

type Kind = 'WEIGHTS' | 'BODYWEIGHT' | 'HOLD';
type Metric = AnalysisFigure['metric'];

/**
 * The numbers the explanations name. They are rules of the backend (`record_rules`), and a test
 * compares them.
 */
export const COUNTED = {
  estimateReps: 12,
  workingSetPercent: 60,
  trendSessions: 4,
  trendDays: 14,
  plateauSessions: 4,
  plateauDays: 21,
} as const;

function metricName(metric: Metric, kind?: Kind): string {
  switch (metric) {
    case 'SESSIONS':
      return 'Sessions';
    case 'SESSIONS_PER_WEEK':
      return 'Sessions a week';
    case 'TRAINING_DAYS':
      return 'Days trained';
    case 'SETS':
      return 'Sets';
    case 'VOLUME':
      return 'Volume';
    case 'SESSION_MINUTES':
      return 'Usual session length';
    case 'AVERAGE_WEIGHT':
      return 'Average working weight';
    case 'HEAVIEST':
      return measureName('WEIGHT', kind);
    case 'ONE_REP_MAX':
      return measureName('ONE_REP_MAX', kind);
    case 'MOST_REPS':
      return measureName('REPS', kind);
    case 'LONGEST_HOLD':
      return measureName('SECONDS', kind);
    default:
      return 'Other';
  }
}

function formatMetric(metric: Metric, value: number): string {
  switch (metric) {
    case 'SESSIONS_PER_WEEK':
      return formatDecimal(value);
    case 'VOLUME':
      return formatKg(value);
    case 'SESSION_MINUTES':
      return formatDuration(value * 60);
    case 'AVERAGE_WEIGHT':
    case 'HEAVIEST':
    case 'ONE_REP_MAX':
      return formatWeight(value);
    case 'MOST_REPS':
      return formatCount(value, 'rep');
    case 'LONGEST_HOLD':
      return formatDuration(value);
    default:
      return formatNumber(value);
  }
}

/** A number of a period as a row: what it is, what it was, and how far apart the two are. */
export type FigureView = { title: string; before: string; amount: string; change?: string };

/** What stands where nothing was measured. A count of nothing is a zero, and that is something else. */
const MISSING = 'No data';

export function figureView(figure: AnalysisFigure, kind?: Kind): FigureView {
  const { metric, value, before } = figure;
  return {
    title: metricName(metric, kind),
    before: `Before: ${before === undefined ? MISSING.toLowerCase() : formatMetric(metric, before)}`,
    amount: value === undefined ? MISSING : formatMetric(metric, value),
    change: changeOf(figure),
  };
}

/**
 * How a number changed, with the share where there is one: `+5 kg (+8.3%)`. After nothing there is no
 * share, and where one of the two was never measured there is no change either.
 */
function changeOf({ metric, change, percent }: AnalysisFigure): string | undefined {
  if (change === undefined) {
    return undefined;
  }
  if (change === 0) {
    return 'No change';
  }
  const amount = `${change > 0 ? '+' : '-'}${formatMetric(metric, Math.abs(change))}`;
  return percent === undefined
    ? amount
    : `${amount} (${percent > 0 ? '+' : ''}${formatDecimal(percent)}%)`;
}

/** An amount that may have a fraction, for what is an estimate: `1.5 reps` a month. */
function roughly(measure: Measure, value: number): string {
  switch (measure) {
    case 'REPS':
      return `${formatDecimal(value)} ${value === 1 ? 'rep' : 'reps'}`;
    case 'SECONDS':
      return value < 60 ? `${formatDecimal(value)} s` : formatDuration(value);
    default:
      return formatWeight(value);
  }
}

/** A measure in the middle of a sentence: `estimated one-rep max`. */
const inSentence = (measure: Measure) => measureName(measure).toLowerCase();

/** Which way an exercise goes, and what that is based on. It is an estimate and reads like one. */
export function trendView({ measure, sessions, direction, perMonth }: ExerciseTrend): {
  title: string;
  line: string;
} {
  if (direction === 'TOO_FEW') {
    return {
      title: 'Too early to say',
      line: `It takes ${COUNTED.trendSessions} sessions over ${COUNTED.trendDays} days or more. This period has ${formatCount(sessions, 'session')} to go by.`,
    };
  }
  const line = `An estimate from ${formatCount(sessions, 'session')}, by the ${inSentence(measure)} of each.`;
  if (direction === 'LEVEL' || perMonth === undefined) {
    return { title: 'About the same', line };
  }
  return {
    title: `${direction === 'UP' ? 'Up' : 'Down'} about ${roughly(measure, Math.abs(perMonth))} a month`,
    line,
  };
}

/** Sessions without a new best. It says what happened and not why: the backend does not know. */
export function plateauView(
  { measure, best, reachedOn, sessions }: ExercisePlateau,
  now: Date = new Date()
): { title: string; line: string } {
  const day = formatHistoryDay(dateOf(reachedOn).toISOString(), now);
  return {
    title: `No new best in ${formatCount(sessions, 'session')}`,
    line: `Your best is still ${formatAmount(measure, best)}, from ${day}.`,
  };
}

/** A record of the timeline as a row: what it was, what it beat, and the set it is from. */
export function recordStepView(step: RecordStep, kind: Kind): { title: string; subtitle: string } {
  const beat =
    step.previous === undefined
      ? 'the first'
      : `+${formatAmount(step.measure, step.value - step.previous)}`;
  return {
    title: formatAmount(step.measure, step.value),
    subtitle: joinMeta(
      measureName(step.measure, kind),
      beat,
      describeSource(step.measure, step)
    ),
  };
}

/** The muscles in the order a body is read, from the top down, with their names. */
export const MUSCLES: Record<Muscle, string> = {
  TRAPS: 'Traps',
  FRONT_DELTS: 'Front shoulders',
  SIDE_DELTS: 'Side shoulders',
  REAR_DELTS: 'Rear shoulders',
  CHEST: 'Chest',
  UPPER_BACK: 'Upper back',
  LATS: 'Lats',
  LOWER_BACK: 'Lower back',
  BICEPS: 'Biceps',
  TRICEPS: 'Triceps',
  FOREARMS: 'Forearms',
  ABS: 'Abs',
  OBLIQUES: 'Obliques',
  GLUTES: 'Glutes',
  QUADS: 'Quads',
  HAMSTRINGS: 'Hamstrings',
  ADDUCTORS: 'Inner thighs',
  CALVES: 'Calves',
};

/** A muscle's name. One this build has never seen is called by the backend's word for it. */
export function muscleName(muscle: string): string {
  if (muscle in MUSCLES) {
    return MUSCLES[muscle as Muscle];
  }
  const words = muscle.toLowerCase().replace(/_/g, ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}

/** The muscles from the top of the body down, the ones this build does not know last. */
export function inBodyOrder(muscles: MuscleAnalysis[]): MuscleAnalysis[] {
  const order = Object.keys(MUSCLES);
  const place = (one: MuscleAnalysis) => {
    const index = order.indexOf(one.muscle);
    return index < 0 ? order.length : index;
  };
  return [...muscles].sort((a, b) => place(a) - place(b));
}

/** The sets of a muscle, the two kinds apart: `12 direct sets · 4 indirect`. */
export function muscleSets({
  directSets,
  indirectSets,
}: Pick<MuscleAnalysis, 'directSets' | 'indirectSets'>): string {
  return `${formatCount(directSets, 'direct set')} · ${formatNumber(indirectSets)} indirect`;
}

/** How often a muscle was trained: in how many sessions, and how many it was before. */
export function muscleSessions({ sessions, sessionsBefore }: MuscleAnalysis): string {
  return `Trained directly in ${formatCount(sessions, 'session')}, ${formatNumber(sessionsBefore)} before`;
}

/** A difference in a count: `+4`, `-2`, `No change`. */
export function countChange(now: number, before: number): string {
  const change = now - before;
  return change === 0 ? 'No change' : `${change > 0 ? '+' : ''}${formatNumber(change)}`;
}

/** How often an exercise was done, as a row. */
export function frequencyView(exercise: ExerciseFrequency): {
  title: string;
  subtitle: string;
} {
  return {
    title: exercise.exerciseName,
    subtitle: joinMeta(
      formatCount(exercise.sessions, 'session'),
      `${formatNumber(exercise.sessionsBefore)} before`,
      formatCount(exercise.sets, 'set')
    ),
  };
}

/** The days somebody trained, in a sentence, for who does not see the calendar. */
export function describeDays(days: string[], weeks: number, weeksTrained: number): string {
  return days.length === 0
    ? 'No days trained.'
    : `Trained on ${formatCount(days.length, 'day')} in ${formatNumber(weeksTrained)} of ${formatCount(weeks, 'week')}, the last on ${formatDate(dateOf(days[days.length - 1]))}.`;
}
