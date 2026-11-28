/**
 * How GymQuest writes numbers and dates, as the design system's "Words" rules say. Everything a
 * screen shows goes through these, so `12,400 kg` reads the same everywhere.
 */

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

/** A whole number with its thousands grouped: `12,400`. */
export function formatNumber(value: number): string {
  const rounded = Math.round(value);
  const digits = Math.abs(rounded)
    .toString()
    .replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  return rounded < 0 ? `-${digits}` : digits;
}

/** An XP amount that is on offer or was paid: `+50 XP`. */
export function formatXpAmount(xp: number): string {
  return `+${formatNumber(xp)} XP`;
}

/** An XP total or distance, which carries no sign: `6,436 XP`. */
export function formatXp(xp: number): string {
  return `${formatNumber(xp)} XP`;
}

/** A weight: `2,880 kg`. */
export function formatKg(kg: number): string {
  return `${formatNumber(kg)} kg`;
}

/** A day and month: `24 Nov`. */
export function formatDate(date: Date): string {
  return `${date.getDate()} ${MONTHS[date.getMonth()]}`;
}

/** The date under a screen title: `Saturday 28 Nov`. */
export function formatLongDate(date: Date): string {
  return `${WEEKDAYS[date.getDay()]} ${formatDate(date)}`;
}

/** `Today`, `Yesterday`, then a short date. Takes a `Date` or an ISO timestamp. */
export function formatDay(value: Date | string, now: Date = new Date()): string {
  const then = typeof value === 'string' ? new Date(value) : value;
  const days = Math.round((startOfDay(now) - startOfDay(then)) / 86_400_000);
  if (days <= 0) {
    return 'Today';
  }
  if (days === 1) {
    return 'Yesterday';
  }
  return formatDate(then);
}

/** Metadata on one line, joined by middle dots: `Today · 6 sets · 2,880 kg`. */
export function joinMeta(...parts: (string | false | null | undefined)[]): string {
  return parts.filter(Boolean).join(' · ');
}

/** Keeps a share of progress between nothing and all of it. */
export function clampFraction(value: number): number {
  if (!Number.isFinite(value)) {
    return 0;
  }
  return Math.min(1, Math.max(0, value));
}

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
}
