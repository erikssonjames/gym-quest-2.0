import type { AxisUnit } from '@/lib/chart';
import { dayOf, lastDays } from '@/lib/days';
import {
  formatClock,
  formatCount,
  formatDate,
  formatDay,
  formatFullDate,
  formatKg,
  formatNumber,
  formatWeight,
  joinMeta,
} from '@/lib/format';

import type { ExerciseHistory, HistorySession, Measure } from './api';
import { describeSource, formatAmount, measureName } from './labels';

/**
 * The history of an exercise as its screen shows it: a chart for each measure and a line for each
 * session. Every number is the backend's; here they are only put in order and written out.
 */

/**
 * What a chart can be of: what a record can be of, the average weight of the working sets, and the
 * weight moved in a whole session.
 */
export type SeriesOf = Measure | 'AVERAGE_WEIGHT' | 'VOLUME';

export type SeriesPoint = {
  /** The session it is from, to open it. */
  workoutId: string;
  at: number;
  value: number;
  /** The value with its unit: `65 kg`. */
  amount: string;
  /** The day, and the set it is from where the amount does not say it: `24 Nov · 60 kg × 8`. */
  detail: string;
};

export type Series = {
  of: SeriesOf;
  name: string;
  unit: AxisUnit;
  /** The earliest first, at least two. */
  points: SeriesPoint[];
};

/** The order the charts stand in. A measure this build has never seen gets none. */
const ORDER: SeriesOf[] = ['WEIGHT', 'ONE_REP_MAX', 'REPS', 'SECONDS', 'AVERAGE_WEIGHT', 'VOLUME'];

const UNITS: Record<SeriesOf, AxisUnit> = {
  WEIGHT: 'kg',
  ONE_REP_MAX: 'kg',
  AVERAGE_WEIGHT: 'kg',
  VOLUME: 'kg',
  REPS: 'reps',
  SECONDS: 'seconds',
};

/** The charts of an exercise. One session is no line, so what was only done once is left out. */
export function seriesOf(history: ExerciseHistory, now: Date = new Date()): Series[] {
  return ORDER.map((of) => ({
    of,
    name: nameOf(of, history.kind),
    unit: UNITS[of],
    points: history.sessions.flatMap((session) => pointOf(session, of, now) ?? []),
  })).filter((series) => series.points.length > 1);
}

function nameOf(of: SeriesOf, kind: ExerciseHistory['kind']): string {
  switch (of) {
    case 'VOLUME':
      return 'Volume in a session';
    case 'AVERAGE_WEIGHT':
      return 'Average working weight';
    default:
      return measureName(of, kind);
  }
}

/** How far back the charts go, for somebody who has all of them. */
export type Range = 'QUARTER' | 'YEAR' | 'ALL';

export const RANGES: { value: Range; label: string }[] = [
  { value: 'QUARTER', label: '90 days' },
  { value: 'YEAR', label: '1 year' },
  { value: 'ALL', label: 'All time' },
];

const DAYS: Record<Exclude<Range, 'ALL'>, number> = { QUARTER: 90, YEAR: 365 };

/** The sessions of a range. Today is one of its days, as it is for the backend. */
export function inRange(
  sessions: HistorySession[],
  range: Range,
  now: Date = new Date()
): HistorySession[] {
  if (range === 'ALL') {
    return sessions;
  }
  const { from } = lastDays(DAYS[range], dayOf(now));
  return sessions.filter((session) => dayOf(new Date(session.at)) >= from);
}

function pointOf(session: HistorySession, of: SeriesOf, now: Date): SeriesPoint | undefined {
  const day = formatHistoryDay(session.at, now);
  const at = new Date(session.at).getTime();
  const { workoutId } = session;
  if (of === 'AVERAGE_WEIGHT') {
    return session.averageWeightKg === undefined
      ? undefined
      : {
          workoutId,
          at,
          value: session.averageWeightKg,
          amount: formatWeight(session.averageWeightKg),
          detail: day,
        };
  }
  if (of === 'VOLUME') {
    return session.volumeKg > 0
      ? {
          workoutId,
          at,
          value: session.volumeKg,
          amount: formatKg(session.volumeKg),
          detail: joinMeta(day, formatCount(session.sets, 'set')),
        }
      : undefined;
  }
  const best = session.bests.find((mark) => mark.measure === of);
  return (
    best && {
      workoutId,
      at,
      value: best.value,
      amount: formatAmount(of, best.value),
      detail: joinMeta(day, describeSource(of, best)),
    }
  );
}

/** A day of a history that can be years long: the year is said when it is not this one. */
export function formatHistoryDay(at: string, now: Date = new Date()): string {
  return new Date(at).getFullYear() === now.getFullYear() ? formatDay(at, now) : formatFullDate(at);
}

/** What stands under the two ends of a chart. Both say their year when the years differ. */
export function endsOf(series: Series): { from: string; to: string } {
  const from = new Date(series.points[0].at);
  const to = new Date(series.points[series.points.length - 1].at);
  const write = from.getFullYear() === to.getFullYear() ? formatDate : formatFullDate;
  return { from: write(from), to: write(to) };
}

/** A number at the side of a chart, as short as it can be said. */
export function formatTick(unit: AxisUnit, value: number): string {
  switch (unit) {
    case 'seconds':
      return formatClock(value);
    case 'reps':
      return formatNumber(value);
    default:
      return formatWeight(value);
  }
}

/** How far the picked point is from the first one: `+5 kg`, `-2 reps`. Nothing for the first itself. */
export function changeSinceFirst(series: Series, index: number): string | undefined {
  if (index === 0) {
    return undefined;
  }
  const change = series.points[index].value - series.points[0].value;
  if (change === 0) {
    return 'No change';
  }
  const size = Math.abs(change);
  const amount =
    series.of === 'VOLUME'
      ? formatKg(size)
      : series.of === 'AVERAGE_WEIGHT'
        ? formatWeight(size)
        : formatAmount(series.of, size);
  return `${change > 0 ? '+' : '-'}${amount}`;
}

/** A chart in a sentence, for somebody who does not see it. */
export function describeSeries(series: Series): string {
  const first = series.points[0];
  const last = series.points[series.points.length - 1];
  const { from, to } = endsOf(series);
  return `${series.name} over ${formatCount(series.points.length, 'session')}: ${first.amount} on ${from}, ${last.amount} on ${to}.`;
}

/**
 * One session as a row next to its day: its best set, and everything else the charts show of it. The
 * day is only written out where its tile does not say it: today, yesterday, or in another year.
 */
export function sessionView(
  session: HistorySession,
  now: Date = new Date()
): { title: string; subtitle: string } {
  const day = formatHistoryDay(session.at, now);
  const mark = (measure: Measure) => session.bests.find((best) => best.measure === measure);
  const heaviest = mark('WEIGHT');
  const oneRepMax = mark('ONE_REP_MAX');
  // Reps and holds before added weight: they are what such an exercise is about.
  const endurance = mark('REPS') ?? mark('SECONDS');
  return {
    title: endurance
      ? joinMeta(
          formatAmount(endurance.measure, endurance.value),
          describeSource(endurance.measure, endurance)
        )
      : ((heaviest && describeSource('WEIGHT', heaviest)) ?? formatCount(session.sets, 'set')),
    subtitle: joinMeta(
      day !== formatDate(new Date(session.at)) && day,
      formatCount(session.sets, 'set'),
      endurance && heaviest && `most added ${formatWeight(heaviest.value)}`,
      session.volumeKg > 0 && formatKg(session.volumeKg),
      oneRepMax && `est. max ${formatWeight(oneRepMax.value)}`
    ),
  };
}
