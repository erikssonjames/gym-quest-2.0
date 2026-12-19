import {
  clampFraction,
  formatClock,
  formatCount,
  formatDay,
  formatDuration,
  formatKg,
  formatLongDate,
  formatNumber,
  formatTime,
  formatWeight,
  formatXp,
  formatXpAmount,
  joinMeta,
} from './format';

describe('formatNumber', () => {
  it('groups thousands', () => {
    expect(formatNumber(0)).toBe('0');
    expect(formatNumber(999)).toBe('999');
    expect(formatNumber(1000)).toBe('1,000');
    expect(formatNumber(12400)).toBe('12,400');
    expect(formatNumber(1234567)).toBe('1,234,567');
  });

  it('rounds to a whole number and keeps the sign', () => {
    expect(formatNumber(1563.6)).toBe('1,564');
    expect(formatNumber(-2500)).toBe('-2,500');
  });
});

describe('amounts with a unit', () => {
  it('signs an XP amount and puts the unit after it', () => {
    expect(formatXpAmount(50)).toBe('+50 XP');
    expect(formatXpAmount(2250)).toBe('+2,250 XP');
  });

  it('leaves a total unsigned', () => {
    expect(formatXp(6436)).toBe('6,436 XP');
  });

  it('writes weight in kg with a space', () => {
    expect(formatKg(2880)).toBe('2,880 kg');
  });
});

describe('formatDay', () => {
  const now = new Date(2026, 10, 28, 9, 30);

  it('names today and yesterday', () => {
    expect(formatDay(new Date(2026, 10, 28, 0, 5), now)).toBe('Today');
    expect(formatDay(new Date(2026, 10, 27, 23, 55), now)).toBe('Yesterday');
  });

  it('falls back to a short date', () => {
    expect(formatDay(new Date(2026, 10, 24, 12), now)).toBe('24 Nov');
    expect(formatDay(new Date(2026, 0, 3, 12), now)).toBe('3 Jan');
  });

  it('treats a time ahead of the clock as today', () => {
    expect(formatDay(new Date(2026, 10, 29, 1), now)).toBe('Today');
  });

  it('reads an ISO timestamp', () => {
    expect(formatDay(new Date(2026, 10, 27, 12).toISOString(), now)).toBe('Yesterday');
  });

  it('counts a day across a clock change', () => {
    // 25 October 2026 is 25 hours long where summer time ends.
    expect(formatDay(new Date(2026, 9, 24, 23), new Date(2026, 9, 26, 1))).toBe('24 Oct');
    expect(formatDay(new Date(2026, 9, 25, 12), new Date(2026, 9, 26, 1))).toBe('Yesterday');
  });
});

describe('formatLongDate', () => {
  it('leads with the weekday', () => {
    expect(formatLongDate(new Date(2026, 10, 28))).toBe('Saturday 28 Nov');
  });
});

describe('joinMeta', () => {
  it('joins what is there with middle dots', () => {
    expect(joinMeta('Today', '6 sets', '2,880 kg')).toBe('Today · 6 sets · 2,880 kg');
    expect(joinMeta('Today', undefined, false, '6 sets')).toBe('Today · 6 sets');
  });
});

describe('clampFraction', () => {
  it('stays between 0 and 1', () => {
    expect(clampFraction(-0.2)).toBe(0);
    expect(clampFraction(0.45)).toBe(0.45);
    expect(clampFraction(1.3)).toBe(1);
    expect(clampFraction(Number.NaN)).toBe(0);
  });
});

describe('what a set records', () => {
  it('writes a weight with its fraction, when it has one', () => {
    expect(formatWeight(60)).toBe('60 kg');
    expect(formatWeight(62.5)).toBe('62.5 kg');
    expect(formatWeight(0.25)).toBe('0.25 kg');
    expect(formatWeight(1002.5)).toBe('1,002.5 kg');
  });

  it('writes a running clock', () => {
    expect(formatClock(8)).toBe('0:08');
    expect(formatClock(1421.9)).toBe('23:41');
    expect(formatClock(3761)).toBe('1:02:41');
    // A phone whose clock was set back does not count below nothing.
    expect(formatClock(-5)).toBe('0:00');
  });

  it('writes a length of time in its two largest units', () => {
    expect(formatDuration(45)).toBe('45 s');
    expect(formatDuration(60)).toBe('1 min');
    expect(formatDuration(90)).toBe('1 min 30 s');
    expect(formatDuration(52 * 60)).toBe('52 min');
    expect(formatDuration(3600)).toBe('1 h');
    expect(formatDuration(72 * 60 + 20)).toBe('1 h 12 min');
  });

  it('counts with the right noun', () => {
    expect(formatCount(1, 'set')).toBe('1 set');
    expect(formatCount(6, 'set')).toBe('6 sets');
    expect(formatCount(1200, 'rep')).toBe('1,200 reps');
  });

  it('writes a time of day on the 24-hour clock', () => {
    expect(formatTime(new Date(2026, 10, 28, 7, 5))).toBe('07:05');
    expect(formatTime(new Date(2026, 10, 28, 18, 30))).toBe('18:30');
  });
});
