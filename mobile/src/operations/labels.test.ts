import type { DataCheck, JobRun, Operations } from '@/operations/api';
import {
  checkLine,
  eventsLine,
  formatBytes,
  formatEvery,
  formatTook,
  jobLine,
  jobTitle,
  jobTrouble,
  troubles,
  verdict,
} from '@/operations/labels';

const NOW = new Date(2026, 10, 30, 15, 0);
const at = (day: number, hour: number, minute: number) =>
  new Date(2026, 10, day, hour, minute).toISOString();

const check = (over: Partial<DataCheck> = {}): DataCheck => ({
  name: 'ledger-adds-up',
  holds: 'XP adds up.',
  status: 'OK',
  violations: 0,
  examples: [],
  checkedAt: at(30, 14, 25),
  ...over,
});

const job = (over: Partial<JobRun> = {}): JobRun => ({
  name: 'session-cleanup',
  state: 'OK',
  expectedEverySeconds: 86_400,
  lastStartedAt: at(30, 3, 10),
  lastSucceededAt: at(30, 3, 10),
  lastDurationMs: 120,
  ...over,
});

const operations = (over: Partial<Operations> = {}): Operations => ({
  at: at(30, 15, 0),
  healthy: true,
  checks: [check()],
  jobs: [job()],
  events: { waiting: 0, late: 0, abandoned: 0 },
  reviews: { open: 0, reportsOpen: 0 },
  databaseBytes: 24_000_000,
  accounts: 3,
  ...over,
});

describe('formatEvery', () => {
  it('uses the largest unit that fits', () => {
    expect(formatEvery(15)).toBe('Every 15 seconds');
    expect(formatEvery(60)).toBe('Every minute');
    expect(formatEvery(300)).toBe('Every 5 minutes');
    expect(formatEvery(3_600)).toBe('Every hour');
    expect(formatEvery(86_400)).toBe('Every day');
    expect(formatEvery(90)).toBe('Every 90 seconds');
  });
});

describe('formatTook and formatBytes', () => {
  it('round to what is worth reading', () => {
    expect(formatTook(120)).toBe('120 ms');
    expect(formatTook(1_430)).toBe('1.4 s');
    expect(formatTook(125_000)).toBe('2 min');
    expect(formatBytes(812_400)).toBe('812 kB');
    expect(formatBytes(24_300_000)).toBe('24 MB');
    expect(formatBytes(1_340_000_000)).toBe('1.3 GB');
  });
});

describe('checkLine', () => {
  it('says when a clean check last ran', () => {
    expect(checkLine(check(), NOW)).toBe('Nothing found today 14:25');
  });

  it('says how much a failing check found and since when', () => {
    expect(
      checkLine(check({ status: 'FAILING', violations: 1_200, failingSince: at(29, 9, 25) }), NOW)
    ).toBe('1,200 found · since yesterday 09:25');
  });

  it('shows why a check could not run', () => {
    expect(
      checkLine(check({ status: 'ERROR', error: 'It did not finish within 30 seconds.' }), NOW)
    ).toBe('It did not finish within 30 seconds.');
    expect(checkLine(check({ status: 'NOT_RUN', checkedAt: undefined }), NOW)).toBe('Has not run yet');
  });
});

describe('jobs', () => {
  it('have a readable name and a line', () => {
    expect(jobTitle('abandoned-workout-cleanup')).toBe('Abandoned workout cleanup');
    expect(jobLine(job(), NOW)).toBe('Every day · last worked today 03:10 · 120 ms');
    expect(jobLine(job({ lastSucceededAt: undefined }), NOW)).toBe('Every day · has never worked · 120 ms');
  });

  it('say what is wrong only when something is', () => {
    expect(jobTrouble(job(), NOW)).toBeUndefined();
    expect(
      jobTrouble(
        job({ state: 'FAILING', lastFailedAt: at(30, 3, 10), lastError: 'IllegalStateException: away' }),
        NOW
      )
    ).toBe('Its last run failed. It failed today 03:10: IllegalStateException: away');
    expect(jobTrouble(job({ state: 'OVERDUE' }), NOW)).toBe(
      'It has not finished a run for more than twice its interval.'
    );
  });
});

describe('the verdict', () => {
  it('is calm while nothing is wrong', () => {
    expect(troubles(operations())).toBe(0);
    expect(verdict(operations())).toBe('Everything is in order');
  });

  it('counts failing checks, troubled jobs and events that are late or given up', () => {
    const troubled = operations({
      checks: [check({ status: 'FAILING', violations: 2 }), check({ status: 'ERROR' }), check()],
      jobs: [job({ state: 'OVERDUE' }), job()],
      events: { waiting: 4, late: 1, abandoned: 2 },
    });
    expect(troubles(troubled)).toBe(5);
    expect(verdict(troubled)).toBe('5 things to look at');
    expect(verdict(operations({ jobs: [job({ state: 'FAILING' })] }))).toBe('1 thing to look at');
  });
});

describe('eventsLine', () => {
  it('lists what waits, the worst first', () => {
    expect(eventsLine({ waiting: 0, late: 0, abandoned: 0 }, NOW)).toBe('Every event was handled');
    expect(
      eventsLine({ waiting: 3, late: 1, abandoned: 2, oldestPublishedAt: at(28, 8, 5) }, NOW)
    ).toBe('2 given up after a day · 1 late · 3 on their way · oldest from 28 Nov 08:05');
  });
});
