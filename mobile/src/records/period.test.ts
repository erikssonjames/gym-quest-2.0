import {
  daysBefore,
  describeCompare,
  describeSpan,
  firstDayNote,
  fromParams,
  lastMonth,
  lengthNote,
  pick,
  toParams,
  withEnd,
} from './period';

const NOW = new Date(2026, 11, 20, 12);
const TODAY = '2026-12-20';
const month = lastMonth(TODAY);

describe('picking a period', () => {
  it('is the last month at first, and as many days for each choice', () => {
    expect(month).toEqual({ choice: '30', period: { from: '2026-11-21', to: TODAY } });
    expect(pick('7', month, TODAY).period).toEqual({ from: '2026-12-14', to: TODAY });
  });

  it('starts other days from the ones that were there, and forgets them for a fixed choice', () => {
    const custom = pick('CUSTOM', month, TODAY);
    expect(custom).toEqual({ choice: 'CUSTOM', period: month.period });
    const compared = { ...custom, baseline: { from: '2025-12-01', to: '2025-12-31' } };
    expect(pick('90', compared, TODAY).baseline).toBeUndefined();
  });

  it('never has its last day before its first', () => {
    const span = { from: '2026-12-01', to: '2026-12-10' };
    expect(withEnd(span, 'from', '2026-12-15')).toEqual({ from: '2026-12-15', to: '2026-12-15' });
    expect(withEnd(span, 'to', '2026-11-15')).toEqual({ from: '2026-11-15', to: '2026-11-15' });
    expect(withEnd(span, 'to', '2026-12-12')).toEqual({ from: '2026-12-01', to: '2026-12-12' });
  });
});

describe('the days in words', () => {
  it('says the years when they are not both this one', () => {
    expect(describeSpan(month.period, NOW)).toBe('21 Nov to 20 Dec');
    expect(describeSpan({ from: '2025-12-21', to: TODAY }, NOW)).toBe('21 Dec 2025 to 20 Dec 2026');
    expect(describeSpan({ from: TODAY, to: TODAY }, NOW)).toBe('20 Dec');
  });

  it('says what they are next to: as many days before them, or the ones that were picked', () => {
    expect(daysBefore(month.period)).toEqual({ from: '2026-10-22', to: '2026-11-20' });
    expect(describeCompare(month, NOW)).toBe(
      '30 days: 21 Nov to 20 Dec, next to 22 Oct to 20 Nov.'
    );
    const baseline = { from: '2026-01-01', to: '2026-01-31' };
    expect(describeCompare({ ...month, baseline }, NOW)).toMatch(/next to 1 Jan to 31 Jan\.$/);
  });
});

test('days from before the first session are not days without training', () => {
  const note = (firstDay: string) =>
    firstDayNote(firstDay, month.period, daysBefore(month.period), NOW);
  expect(note('2026-12-01')).toMatch(/^Your first session was on 1 Dec, so there is nothing/);
  expect(note('2026-11-01')).toMatch(/^Your first session was on 1 Nov, so the days before/);
  expect(note('2026-10-22')).toBeUndefined();
});

test('two periods of different lengths say so', () => {
  expect(lengthNote(month.period, daysBefore(month.period))).toBeUndefined();
  expect(lengthNote(month.period, { from: '2026-10-01', to: '2026-10-31' })).toBe(
    'You compare 30 days with 31 days, so totals are not like for like. Sessions a week are.'
  );
});

describe('the days in an address', () => {
  it('come out as they went in', () => {
    const picked = {
      choice: 'CUSTOM' as const,
      period: { from: '2026-12-01', to: '2026-12-10' },
      baseline: { from: '2025-12-01', to: '2025-12-10' },
    };
    expect(fromParams(toParams(picked), TODAY)).toEqual(picked);
    expect(fromParams(toParams(month), TODAY)).toEqual(month);
  });

  it('are the last month when there are none, or none that make sense', () => {
    expect(fromParams({}, TODAY)).toEqual(month);
    expect(fromParams({ from: 'yesterday', to: TODAY }, TODAY)).toEqual(month);
    expect(fromParams({ from: TODAY, to: '2026-12-01' }, TODAY)).toEqual(month);
  });
});
