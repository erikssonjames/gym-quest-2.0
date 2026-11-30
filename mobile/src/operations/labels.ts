import { formatCount, formatDayInSentence, formatNumber, formatTime, joinMeta } from '@/lib/format';
import type { DataCheck, JobRun, Operations } from '@/operations/api';

/** What the operations screen says in words. The numbers and the sentences come from the backend. */

/** `today 14:25`, `yesterday 03:10`, `24 Nov 03:10`. */
export function formatMoment(value: string, now: Date = new Date()): string {
  return `${formatDayInSentence(value, now)} ${formatTime(value)}`;
}

/** How often a job runs: `Every 15 seconds`, `Every 5 minutes`, `Every hour`, `Every day`. */
export function formatEvery(seconds: number): string {
  const units: [number, string][] = [
    [86_400, 'day'],
    [3_600, 'hour'],
    [60, 'minute'],
    [1, 'second'],
  ];
  for (const [size, unit] of units) {
    if (seconds >= size && seconds % size === 0) {
      const count = seconds / size;
      return count === 1 ? `Every ${unit}` : `Every ${formatNumber(count)} ${unit}s`;
    }
  }
  return `Every ${formatNumber(seconds)} seconds`;
}

/** How long a run took: `120 ms`, `1.4 s`, `2 min`. */
export function formatTook(milliseconds: number): string {
  if (milliseconds < 1_000) {
    return `${formatNumber(milliseconds)} ms`;
  }
  if (milliseconds < 60_000) {
    return `${(milliseconds / 1_000).toFixed(1)} s`;
  }
  return `${formatNumber(Math.round(milliseconds / 60_000))} min`;
}

/** A size on disk: `812 kB`, `24 MB`, `1.3 GB`. */
export function formatBytes(bytes: number): string {
  if (bytes < 1_000_000) {
    return `${formatNumber(Math.round(bytes / 1_000))} kB`;
  }
  if (bytes < 1_000_000_000) {
    return `${formatNumber(Math.round(bytes / 1_000_000))} MB`;
  }
  return `${(bytes / 1_000_000_000).toFixed(1)} GB`;
}

/** A job's name as a title: `abandoned-workout-cleanup` becomes `Abandoned workout cleanup`. */
export function jobTitle(name: string): string {
  const words = name.replaceAll('-', ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}

/** The line under a check: when it last ran and what it found. */
export function checkLine(check: DataCheck, now: Date = new Date()): string {
  switch (check.status) {
    case 'NOT_RUN':
      return 'Has not run yet';
    case 'ERROR':
      return check.error ?? 'It could not run.';
    case 'FAILING':
      return joinMeta(
        `${formatNumber(check.violations)} found`,
        check.failingSince && `since ${formatMoment(check.failingSince, now)}`
      );
    case 'OK':
      return check.checkedAt ? `Nothing found ${formatMoment(check.checkedAt, now)}` : 'Nothing found';
  }
}

/** The line under a job: how often it runs, when it last worked and how long that took. */
export function jobLine(job: JobRun, now: Date = new Date()): string {
  const last = job.lastSucceededAt
    ? `last worked ${formatMoment(job.lastSucceededAt, now)}`
    : 'has never worked';
  return joinMeta(formatEvery(job.expectedEverySeconds), last, formatTook(job.lastDurationMs));
}

/** What is wrong with a job, as a sentence, or undefined while it is well. */
export function jobTrouble(job: JobRun, now: Date = new Date()): string | undefined {
  if (job.state === 'OK') {
    return undefined;
  }
  const failed = job.lastFailedAt ? ` It failed ${formatMoment(job.lastFailedAt, now)}` : '';
  const why = job.lastError ? `${failed ? ':' : ' Last failure:'} ${job.lastError}` : failed ? '.' : '';
  return job.state === 'OVERDUE'
    ? `It has not finished a run for more than twice its interval.${failed}${why}`
    : `Its last run failed.${failed}${why}`;
}

/** How many things on the screen need somebody to look. */
export function troubles(operations: Operations): number {
  return (
    operations.checks.filter((check) => check.status === 'FAILING' || check.status === 'ERROR').length +
    operations.jobs.filter((job) => job.state !== 'OK').length +
    (operations.events.late > 0 ? 1 : 0) +
    (operations.events.abandoned > 0 ? 1 : 0)
  );
}

/** The one sentence at the top of the screen. */
export function verdict(operations: Operations): string {
  const count = troubles(operations);
  return count === 0 ? 'Everything is in order' : `${formatCount(count, 'thing')} to look at`;
}

/** The line about the events between modules. */
export function eventsLine(events: Operations['events'], now: Date = new Date()): string {
  if (events.waiting + events.late + events.abandoned === 0) {
    return 'Every event was handled';
  }
  return joinMeta(
    events.abandoned > 0 && `${formatNumber(events.abandoned)} given up after a day`,
    events.late > 0 && `${formatNumber(events.late)} late`,
    events.waiting > 0 && `${formatNumber(events.waiting)} on their way`,
    events.oldestPublishedAt && `oldest from ${formatMoment(events.oldestPublishedAt, now)}`
  );
}
