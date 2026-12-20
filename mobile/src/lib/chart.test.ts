import { axisTicks, fractionOf, nearestIndex } from './chart';

describe('axisTicks', () => {
  it('holds every value between round numbers, on at most four lines', () => {
    expect(axisTicks([60, 62.5, 70], 'kg')).toEqual([60, 65, 70]);
    expect(axisTicks([8, 9, 12], 'reps')).toEqual([8, 10, 12]);
    expect(axisTicks([45, 100], 'seconds')).toEqual([30, 60, 90, 120]);
    expect(axisTicks([1840, 12400], 'kg')).toEqual([0, 5000, 10000, 15000]);
  });

  it('never divides a rep', () => {
    expect(axisTicks([10, 11], 'reps')).toEqual([10, 11]);
  });

  it('puts one and the same value in the middle, and zero at the foot', () => {
    expect(axisTicks([60, 60], 'kg')).toEqual([59, 60, 61]);
    expect(axisTicks([0, 0], 'reps')).toEqual([0, 1]);
  });

  it('goes on past the largest step', () => {
    const ticks = axisTicks([0, 400000], 'kg');
    expect(ticks.length).toBeLessThanOrEqual(4);
    expect(ticks[ticks.length - 1]).toBeGreaterThanOrEqual(400000);
  });
});

test('fractionOf is the middle when there is nothing to be between', () => {
  expect(fractionOf(5, 0, 10)).toBe(0.5);
  expect(fractionOf(10, 0, 10)).toBe(1);
  expect(fractionOf(7, 7, 7)).toBe(0.5);
});

test('nearestIndex finds the closest place, and the later one of two that share it', () => {
  expect(nearestIndex([0, 50, 100], 70)).toBe(1);
  expect(nearestIndex([0, 50, 100], -20)).toBe(0);
  expect(nearestIndex([0, 50, 100], 900)).toBe(2);
  expect(nearestIndex([10, 10], 10)).toBe(1);
});
