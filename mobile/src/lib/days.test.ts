import { addDays, addMonths, dateOf, dayOf, daysBetween, lastDays, lengthOf, monthOf, weeksOf } from './days';

test('a day is the one it is where the phone is, early and late', () => {
  expect(dayOf(new Date(2026, 11, 20, 0, 1))).toBe('2026-12-20');
  expect(dayOf(new Date(2026, 11, 20, 23, 59))).toBe('2026-12-20');
  expect(dayOf(dateOf('2026-01-05'))).toBe('2026-01-05');
});

test('days are counted over months, years and the days the clock changes', () => {
  expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
  expect(addDays('2028-03-01', -1)).toBe('2028-02-29');
  // The clocks change on 29 March and 25 October 2026 in Europe, on 8 March and 1 November in America.
  expect(daysBetween('2026-03-01', '2026-04-01')).toBe(31);
  expect(daysBetween('2026-10-01', '2026-11-30')).toBe(60);
});

test('the last days end today and count it', () => {
  expect(lastDays(7, '2026-12-20')).toEqual({ from: '2026-12-14', to: '2026-12-20' });
  expect(lengthOf(lastDays(90, '2026-12-20'))).toBe(90);
  expect(lastDays(1, '2026-12-20')).toEqual({ from: '2026-12-20', to: '2026-12-20' });
});

test('weeks go from Monday to Sunday, whole', () => {
  // 20 December 2026 is a Sunday.
  expect(weeksOf({ from: '2026-12-19', to: '2026-12-20' })).toHaveLength(1);
  const weeks = weeksOf({ from: '2026-12-20', to: '2026-12-21' });
  expect(weeks).toHaveLength(2);
  expect(weeks[0][0]).toBe('2026-12-14');
  expect(weeks[1][6]).toBe('2026-12-27');
});

test('months have their own lengths', () => {
  expect(monthOf('2027-02-10')).toEqual({ from: '2027-02-01', to: '2027-02-28' });
  expect(addMonths('2026-12-31', 2)).toBe('2027-02-01');
  expect(addMonths('2026-01-31', -1)).toBe('2025-12-01');
});
