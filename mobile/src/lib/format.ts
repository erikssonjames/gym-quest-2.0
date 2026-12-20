/**
 * How HeroWeight writes numbers and dates, as the design system's "Words" rules say. Everything a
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

/** The weight of one set, which can have a fraction: `62.5 kg`. */
export function formatWeight(kg: number): string {
  return `${formatDecimal(kg)} kg`;
}

/** A number that need not be whole, with two decimals at most: `62.5`, `1.25`, `-0.5`. */
export function formatDecimal(value: number): string {
  const rounded = Math.round(value * 100) / 100;
  const size = Math.abs(rounded);
  const whole = Math.trunc(size);
  const fraction = size - whole;
  const decimals = fraction === 0 ? '' : fraction.toFixed(2).slice(1).replace(/\.?0+$/, '');
  return `${rounded < 0 ? '-' : ''}${formatNumber(whole)}${decimals}`;
}

/**
 * A length of time from seconds, in its two largest units: `45 s`, `1 min 30 s`, `52 min`,
 * `1 h 12 min`.
 */
export function formatDuration(seconds: number): string {
  const total = Math.max(0, Math.round(seconds));
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  const rest = total % 60;
  if (hours > 0) {
    return minutes > 0 ? `${hours} h ${minutes} min` : `${hours} h`;
  }
  if (minutes > 0) {
    return rest > 0 ? `${minutes} min ${rest} s` : `${minutes} min`;
  }
  return `${rest} s`;
}

/** A clock that is running, from seconds: `0:08`, `23:41`, `1:02:41`. */
export function formatClock(seconds: number): string {
  const total = Math.max(0, Math.floor(seconds));
  const two = (value: number) => value.toString().padStart(2, '0');
  const hours = Math.floor(total / 3600);
  const minutes = Math.floor((total % 3600) / 60);
  return hours > 0
    ? `${hours}:${two(minutes)}:${two(total % 60)}`
    : `${minutes}:${two(total % 60)}`;
}

/** A count with its noun: `1 set`, `6 sets`. */
export function formatCount(count: number, singular: string, plural: string = `${singular}s`): string {
  return `${formatNumber(count)} ${count === 1 ? singular : plural}`;
}

/** A time of day on the 24-hour clock: `18:05`. Takes a `Date` or an ISO timestamp. */
export function formatTime(value: Date | string): string {
  const date = typeof value === 'string' ? new Date(value) : value;
  return `${date.getHours().toString().padStart(2, '0')}:${date.getMinutes().toString().padStart(2, '0')}`;
}

/** A day and month: `24 Nov`. */
export function formatDate(date: Date): string {
  return `${date.getDate()} ${MONTHS[date.getMonth()]}`;
}

/**
 * A day with its year, for one that can be a year away: `20 Jan 2027`. Takes a `Date` or an ISO
 * timestamp.
 */
export function formatFullDate(value: Date | string): string {
  const date = typeof value === 'string' ? new Date(value) : value;
  return `${formatDate(date)} ${date.getFullYear()}`;
}

/** The date under a screen title: `Saturday 28 Nov`. */
export function formatLongDate(date: Date): string {
  return `${WEEKDAYS[date.getDay()]} ${formatDate(date)}`;
}

/** A day as a leaf of a calendar shows it, and as a screen reader says it. */
export function calendarDay(
  value: Date | string,
  now: Date = new Date()
): { month: string; day: string; spoken: string } {
  const date = typeof value === 'string' ? new Date(value) : value;
  return {
    month: MONTHS[date.getMonth()],
    day: formatNumber(date.getDate()),
    spoken: formatDay(date, now),
  };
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

/** The same day in the middle of a sentence: `today`, `yesterday`, `24 Nov`. */
export function formatDayInSentence(value: Date | string, now: Date = new Date()): string {
  const day = formatDay(value, now);
  return day === 'Today' || day === 'Yesterday' ? day.toLowerCase() : day;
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
