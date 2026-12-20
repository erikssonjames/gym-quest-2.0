/**
 * The numbers behind a line chart: where its axis starts and ends, which lines it gets, and which
 * point is meant by a finger. `ui/line-chart.tsx` draws what is worked out here.
 */

/** What an axis counts, which decides what a round number is: 90 reads well as seconds, not as reps. */
export type AxisUnit = 'kg' | 'reps' | 'seconds';

const STEPS: Record<AxisUnit, number[]> = {
  kg: [1, 2.5, 5, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10000, 25000],
  reps: [1, 2, 5, 10, 20, 50, 100, 200, 500],
  seconds: [5, 10, 15, 30, 60, 120, 300, 600, 900, 1800, 3600],
};

/** At most this many gaps between the lines, so four lines at most. */
const GAPS = 3;

/**
 * The values the lines of the axis stand at, the lowest first: round numbers that hold every value
 * between them. The axis need not start at zero, since a line shows change and not size.
 */
export function axisTicks(values: number[], unit: AxisUnit): number[] {
  const low = Math.min(...values);
  const high = Math.max(...values);
  const steps = STEPS[unit];
  let step = steps[0];
  for (let index = 1; gaps(low, high, step) > GAPS; index++) {
    // Past the last of the steps it goes on by doubling.
    step = steps[index] ?? step * 2;
  }
  let first = Math.floor(low / step);
  let last = Math.ceil(high / step);
  if (first === last) {
    // Every value is the same round number: it goes in the middle, or at the foot when it is 0.
    first = Math.max(0, first - 1);
    last += 1;
  }
  return Array.from({ length: last - first + 1 }, (_, index) => (first + index) * step);
}

function gaps(low: number, high: number, step: number): number {
  return Math.ceil(high / step) - Math.floor(low / step);
}

/** How far along a value is from one end to the other, from 0 to 1. In the middle when both are one. */
export function fractionOf(value: number, from: number, to: number): number {
  return to === from ? 0.5 : (value - from) / (to - from);
}

/** Which of these places, from left to right, is the closest to `x`. */
export function nearestIndex(places: number[], x: number): number {
  let nearest = 0;
  places.forEach((place, index) => {
    if (Math.abs(place - x) <= Math.abs(places[nearest] - x)) {
      nearest = index;
    }
  });
  return nearest;
}
