import { addDays, dateOf, lastDays, lengthOf, type Span } from '@/lib/days';
import { formatCount, formatDate, formatFullDate } from '@/lib/format';

import type { Compare } from './api';

/** What the analysis looks at: the last so many days, or days somebody picked. */
export type PeriodChoice = '7' | '30' | '90' | '365' | 'CUSTOM';

export const PERIODS: { value: PeriodChoice; label: string }[] = [
  { value: '7', label: 'Week' },
  { value: '30', label: 'Month' },
  { value: '90', label: '90 days' },
  { value: '365', label: 'Year' },
  { value: 'CUSTOM', label: 'Other days' },
];

/** A choice and the days it comes to. */
export type Picked = Compare & { choice: PeriodChoice };

/**
 * Picks one of the choices. A fixed one is next to the days before it. Other days start as the ones
 * that were there, to be changed from.
 */
export function pick(choice: PeriodChoice, before: Picked, today: string): Picked {
  return choice === 'CUSTOM'
    ? { ...before, choice }
    : { choice, period: lastDays(Number(choice), today) };
}

export function lastMonth(today: string): Picked {
  return { choice: '30', period: lastDays(30, today) };
}

/** Moves one end of some days. The other end comes along when it would be on the wrong side. */
export function withEnd(span: Span, end: 'from' | 'to', day: string): Span {
  return end === 'from'
    ? { from: day, to: day > span.to ? day : span.to }
    : { from: day < span.from ? day : span.from, to: day };
}

/** The days a period is compared with when no others are picked: as many, right before it. */
export function daysBefore(period: Span): Span {
  return { from: addDays(period.from, -lengthOf(period)), to: addDays(period.from, -1) };
}

/** `21 Nov to 20 Dec`, with the years when they are not both this one. */
export function describeSpan({ from, to }: Span, now: Date = new Date()): string {
  const first = dateOf(from);
  const last = dateOf(to);
  const thisYear = now.getFullYear();
  const write =
    first.getFullYear() === thisYear && last.getFullYear() === thisYear ? formatDate : formatFullDate;
  return from === to ? write(first) : `${write(first)} to ${write(last)}`;
}

/** The line under the title of an analysis: `30 days: 21 Nov to 20 Dec, next to 22 Oct to 20 Nov.` */
export function describeCompare({ period, baseline }: Compare, now: Date = new Date()): string {
  const days = formatCount(lengthOf(period), 'day');
  return `${days}: ${describeSpan(period, now)}, next to ${describeSpan(baseline ?? daysBefore(period), now)}.`;
}

/**
 * What to know about the days from before the first session: nothing was done then, and that is not the
 * same as having done less. Nothing when the first session is earlier than all of the days.
 */
export function firstDayNote(
  firstDay: string,
  period: Span,
  baseline: Span,
  now: Date = new Date()
): string | undefined {
  const first = describeSpan({ from: firstDay, to: firstDay }, now);
  if (firstDay > baseline.to) {
    return `Your first session was on ${first}, so there is nothing to compare with yet.`;
  }
  if (firstDay > baseline.from && baseline.from < period.from) {
    return `Your first session was on ${first}, so the days before have less in them.`;
  }
  return undefined;
}

/** What to know about two periods of which one is longer: its totals are of more days. */
export function lengthNote(period: Span, baseline: Span): string | undefined {
  const [now, before] = [lengthOf(period), lengthOf(baseline)];
  return now === before
    ? undefined
    : `You compare ${formatCount(now, 'day')} with ${formatCount(before, 'day')}, so totals are not like for like. Sessions a week are.`;
}

/** The days as the address of a screen carries them, so that the next screen is about the same ones. */
export function toParams({ choice, period, baseline }: Picked): Record<string, string> {
  return {
    choice,
    ...period,
    ...(baseline && { baselineFrom: baseline.from, baselineTo: baseline.to }),
  };
}

const DAY = /^\d{4}-\d{2}-\d{2}$/;

/** The days an address carries. Without any, or with what is no day, it is the last month. */
export function fromParams(
  params: Record<string, string | string[] | undefined>,
  today: string
): Picked {
  const day = (name: string) => {
    const value = params[name];
    return typeof value === 'string' && DAY.test(value) ? value : undefined;
  };
  const span = (from?: string, to?: string) => (from && to && from <= to ? { from, to } : undefined);
  const period = span(day('from'), day('to'));
  if (!period) {
    return lastMonth(today);
  }
  return {
    choice: PERIODS.find(({ value }) => value === params.choice)?.value ?? 'CUSTOM',
    period,
    baseline: span(day('baselineFrom'), day('baselineTo')),
  };
}
