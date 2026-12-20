import { addDays, dateOf } from '@/lib/days';
import {
  formatCount,
  formatDate,
  formatDecimal,
  formatDuration,
  formatKg,
  formatNumber,
  formatXp,
  joinMeta,
} from '@/lib/format';
import { muscleName } from '@/records/analysis';
import { formatHistoryDay } from '@/records/history';
import { formatAmount, measureName } from '@/records/labels';
import { describeSpan } from '@/records/period';
import { skillOf } from '@/progression/labels';
import { progressLabel } from '@/quests/labels';

import type {
  Count,
  ReportComparison,
  ReportImprovement,
  ReportInsights,
  ReportMilestones,
  ReportMuscle,
  ReportPlateau,
  WeeklyReport,
  WeeklyReportSummary,
} from './api';

/**
 * How a weekly report reads. It says what was done and what changed, with the numbers the backend
 * worked out, and never whether that was enough: no praise, and nothing about the weeks without
 * training (`docs/decisions/0053`).
 */

/** How many weeks the backend averages, and over how many it counts the days trained. Rules of `record_rules`. */
export const REPORTED = { averageWeeks: 4, consistencyWeeks: 8, listed: 3 } as const;

/** The week a report is of: `9 Nov to 15 Nov`, with the years when they are not this one. */
export function weekName({ from, to }: { from: string; to: string }, now: Date = new Date()): string {
  return describeSpan({ from, to }, now);
}

/** A report as a line of the archive: `3 sessions · 1,240 XP · 2 records`. */
export function summaryLine({ sessions, xp, records }: WeeklyReportSummary): string {
  return joinMeta(
    formatCount(sessions, 'session'),
    formatXp(xp),
    records > 0 && formatCount(records, 'record')
  );
}

/** When the next report is written, which is always a Monday: `Ready on Monday 21 Dec at 08:00, …`. */
export function comingLine(readyAt: string): string {
  const at = new Date(readyAt);
  const time = `${String(at.getHours()).padStart(2, '0')}:${String(at.getMinutes()).padStart(2, '0')}`;
  return `Ready on Monday ${formatDate(at)} at ${time}, and changed when a session of the week is.`;
}

const COUNTS: Record<string, string> = {
  SESSIONS: 'Sessions',
  TRAINING_DAYS: 'Days trained',
  SETS: 'Sets',
  VOLUME: 'Volume',
  MINUTES: 'Time trained',
};

/** What a count is called. Counts are the backend's, so one this build has never seen still has a name. */
export function countName(count: Count): string {
  return COUNTS[count] ?? 'Other';
}

/** A count of the week with its unit. An average can have a fraction, and says it; time is in whole minutes. */
export function formatCountValue(count: Count, value: number): string {
  switch (count) {
    case 'VOLUME':
      return formatKg(value);
    case 'MINUTES':
      return formatDuration(Math.round(value) * 60);
    default:
      return formatDecimal(value);
  }
}

/** A count next to the weeks before: what it was last week and on average, and the difference. */
export function comparisonView({ count, value, lastWeek, average }: ReportComparison): {
  title: string;
  amount: string;
  lines: string[];
} {
  const lines: string[] = [];
  if (lastWeek !== undefined) {
    lines.push(`Last week ${formatCountValue(count, lastWeek)}, ${difference(count, value, lastWeek)}`);
  }
  if (average !== undefined) {
    lines.push(
      `Average of ${REPORTED.averageWeeks} weeks ${formatCountValue(count, average)}, ${difference(count, value, average)}`
    );
  }
  return { title: countName(count), amount: formatCountValue(count, value), lines };
}

/** `2 more`, `30 min less`, `the same`. It says which way, and nothing about whether that is good. */
function difference(count: Count, now: number, before: number): string {
  const change = Math.round((now - before) * 10) / 10;
  if (change === 0) {
    return 'the same';
  }
  return `${formatCountValue(count, Math.abs(change))} ${change > 0 ? 'more' : 'less'}`;
}

/**
 * What to know when there is less to compare with than usual. Nothing once the week has its average.
 * The first week is the baseline: the ones after it are compared with it.
 */
export function baselineNote(
  report: Pick<WeeklyReport, 'from' | 'first'>,
  insights: Pick<ReportInsights, 'averagesFrom'>
): string | undefined {
  const averages = formatDate(dateOf(insights.averagesFrom));
  if (report.first) {
    return `This is your first week, the one the next weeks are compared with. From next week on a report shows the week before it, and from the week of ${averages} the average of ${REPORTED.averageWeeks} weeks as well.`;
  }
  if (insights.averagesFrom > report.from) {
    return `The average of ${REPORTED.averageWeeks} weeks is shown from the week of ${averages} on, when there are ${REPORTED.averageWeeks} weeks before it.`;
  }
  return undefined;
}

/** The first week, for somebody who is not shown what a week is compared with. */
export const FIRST_WEEK = 'This is your first week: the reports after it count from here.';

/** An exercise whose best went up: where from, where to, and what that is based on. */
export function improvementView(
  { exerciseName, kind, measure, before, now, percent, sessions }: ReportImprovement,
  today: Date = new Date()
): { title: string; subtitle: string; line: string } {
  return {
    title: exerciseName,
    subtitle: `${formatAmount(measure, before.value)} to ${formatAmount(measure, now.value)} (+${formatDecimal(percent)}%)`,
    line: joinMeta(
      measureName(measure, kind),
      `the best of the last ${REPORTED.averageWeeks} weeks next to the ${REPORTED.averageWeeks} before`,
      `${formatCount(sessions, 'session')}, the best on ${formatHistoryDay(dateOf(now.day).toISOString(), today)}`
    ),
  };
}

/** An exercise without a new best for a while. It says what happened, not why. */
export function plateauView(
  { exerciseName, kind, measure, best, sessions }: ReportPlateau,
  today: Date = new Date()
): { title: string; subtitle: string } {
  return {
    title: exerciseName,
    subtitle: `No new best in ${formatCount(sessions, 'session')}. ${measureName(measure, kind)} still ${formatAmount(measure, best.value)}, from ${formatHistoryDay(dateOf(best.day).toISOString(), today)}.`,
  };
}

/** A muscle's sets of the week, the two kinds apart, and what a week usually had. */
export function muscleView({ muscle, directSets, indirectSets, averageDirectSets }: ReportMuscle): {
  title: string;
  subtitle: string;
} {
  return {
    title: muscleName(muscle),
    subtitle: joinMeta(
      formatCount(directSets, 'direct set'),
      `${formatNumber(indirectSets)} indirect`,
      averageDirectSets !== undefined &&
        `${formatDecimal(averageDirectSets)} direct a week before`
    ),
  };
}

/** The days trained in each of the last weeks, for who does not see the bars. */
export function describeWeeks(weeks: { from: string; days: number }[]): string {
  if (weeks.length === 0) {
    return '';
  }
  const trained = weeks.filter((week) => week.days > 0).length;
  return `Trained in ${formatNumber(trained)} of the last ${formatCount(weeks.length, 'week')}: ${weeks
    .map((week) => formatNumber(week.days))
    .join(', ')} days, the earliest first.`;
}

/** The Monday a bar of the days trained stands for: `9 Nov`. */
export function weekLabel(monday: string): string {
  return formatDate(dateOf(monday));
}

/** What was closest when the week ended, as rows: the next level, a skill's next level, badge tiers. */
export function milestoneViews(
  milestones: ReportMilestones
): { key: string; title: string; subtitle: string; progress?: number }[] {
  const rows: { key: string; title: string; subtitle: string; progress?: number }[] = [
    {
      key: 'level',
      title: `Level ${formatNumber(milestones.nextLevel)}`,
      subtitle: `${formatXp(milestones.xpToNextLevel)} to go`,
    },
  ];
  if (milestones.skill) {
    rows.push({
      key: 'skill',
      title: `${skillOf(milestones.skill.skill).label} level ${formatNumber(milestones.skill.level)}`,
      subtitle: `${formatXp(milestones.skill.xpToGo)} to go`,
    });
  }
  for (const badge of milestones.badges) {
    rows.push({
      key: `badge:${badge.badgeId}`,
      title: `${badge.name}, tier ${formatNumber(badge.tier)}`,
      subtitle: progressLabel(badge.metric, badge.progress, badge.target),
      progress: badge.target > 0 ? badge.progress / badge.target : 0,
    });
  }
  return rows;
}

/** The levels of the week: `Level 11 to 12 · Iron`, or `Level 12 · Iron` when it stayed. */
export function levelLine({ xp }: Pick<WeeklyReport, 'xp'>): string {
  const level =
    xp.levelBefore === xp.level
      ? `Level ${formatNumber(xp.level)}`
      : `Level ${formatNumber(xp.levelBefore)} to ${formatNumber(xp.level)}`;
  return joinMeta(level, xp.rankName);
}

/** Where the XP of the week came from: `Workouts 540 · Quests 50 · Badges 50`. */
export function xpSources({ xp }: Pick<WeeklyReport, 'xp'>): string {
  return joinMeta(
    `Workouts ${formatNumber(xp.workouts)}`,
    xp.quests > 0 && `Quests ${formatNumber(xp.quests)}`,
    xp.badges > 0 && `Badges ${formatNumber(xp.badges)}`
  );
}

/** A session of the week as a row: its day and what it had. */
export function sessionLine({ sets, minutes }: { sets: number; minutes: number }): string {
  return joinMeta(formatCount(sets, 'set'), minutes > 0 && formatDuration(minutes * 60));
}

/** The days of a week, for the link to its sets of a muscle: Monday to Sunday. */
export function daysOf(report: Pick<WeeklyReport, 'from'>): { from: string; to: string } {
  return { from: report.from, to: addDays(report.from, 6) };
}

/** One statistic of a report that the player can put on a picture to share. */
export type Shareable = { key: string; label: string; value: string; short: boolean };

/**
 * Everything of a report that can be shared, in the order of the report. Nothing on it says who the
 * player is: what goes on the picture is chosen one statistic at a time.
 */
export function shareables(report: WeeklyReport): Shareable[] {
  const list: Shareable[] = report.counts.map((one) => ({
    key: `count:${one.count}`,
    label: countName(one.count),
    value: formatCountValue(one.count, one.value),
    short: true,
  }));
  list.push({ key: 'xp', label: 'XP earned', value: formatXp(report.xp.total), short: true });
  list.push({ key: 'level', label: 'Level', value: levelLine(report), short: false });
  report.records.forEach((record, index) =>
    list.push({ key: `record:${index}`, label: 'Personal record', value: record.text, short: false })
  );
  report.insights?.improvements.forEach((one) =>
    list.push({
      key: `improved:${one.exerciseId}`,
      label: `${one.exerciseName}, ${measureName(one.measure, one.kind).toLowerCase()}`,
      value: improvementView(one).subtitle,
      short: false,
    })
  );
  return list;
}

/** What is ticked to be shared at first: the counts that are not nothing, and the XP. */
export function sharedAtFirst(report: WeeklyReport): Set<string> {
  return new Set([
    ...report.counts.filter((one) => one.value > 0).map((one) => `count:${one.count}`),
    'xp',
  ]);
}
