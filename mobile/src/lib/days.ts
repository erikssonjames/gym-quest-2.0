/**
 * Days of a calendar, as the backend writes them: `2026-12-20`. They are days and not moments, so
 * nothing here asks what time it is, and a day with 23 or 25 hours counts as one.
 */

/** Some days in a row, the first and the last one included. */
export type Span = { from: string; to: string };

/** The day it is where the phone is. */
export function dayOf(date: Date): string {
  const two = (value: number) => value.toString().padStart(2, '0');
  return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}`;
}

/** Midday of a day where the phone is, for the functions that write dates. No clock change is near it. */
export function dateOf(day: string): Date {
  const [year, month, date] = day.split('-').map(Number);
  return new Date(year, month - 1, date, 12);
}

export function addDays(day: string, days: number): string {
  const date = dateOf(day);
  date.setDate(date.getDate() + days);
  return dayOf(date);
}

/** How many days lie from one to the other: 1 from today to tomorrow. */
export function daysBetween(from: string, to: string): number {
  return Math.round((dateOf(to).getTime() - dateOf(from).getTime()) / 86_400_000);
}

/** So many days up to this one, which counts as one of them. */
export function lastDays(days: number, today: string): Span {
  return { from: addDays(today, 1 - days), to: today };
}

export function lengthOf(span: Span): number {
  return daysBetween(span.from, span.to) + 1;
}

/** The Monday a day's week starts with. */
export function mondayOf(day: string): string {
  return addDays(day, -((dateOf(day).getDay() + 6) % 7));
}

/** The weeks that some days touch, each from Monday to Sunday, with the days around them in it too. */
export function weeksOf({ from, to }: Span): string[][] {
  const weeks: string[][] = [];
  for (let monday = mondayOf(from); monday <= to; monday = addDays(monday, 7)) {
    weeks.push(Array.from({ length: 7 }, (_, index) => addDays(monday, index)));
  }
  return weeks;
}

/** The month a day is in, from its first day to its last. */
export function monthOf(day: string): Span {
  const date = dateOf(day);
  return {
    from: dayOf(new Date(date.getFullYear(), date.getMonth(), 1, 12)),
    to: dayOf(new Date(date.getFullYear(), date.getMonth() + 1, 0, 12)),
  };
}

/** The first day of the month so many months away. */
export function addMonths(day: string, months: number): string {
  const date = dateOf(day);
  return dayOf(new Date(date.getFullYear(), date.getMonth() + months, 1, 12));
}
