import { mirror } from './shapes';

/**
 * A body from the front and from behind, with the muscles the analysis counts. Like the rest of the
 * art it is numbers: the left half of every part, mirrored to the right one. `ui/body-map.tsx`
 * colours the parts. The names are the backend's (`com.heroweight.training.Muscle`).
 */

/** The box one body is drawn in. */
export const BODY = { width: 100, height: 208 };

export type BodySide = 'front' | 'back';

const bothSides = (d: string) => `${d} ${mirror(d, BODY.width)}`;

const HALF_BODY =
  'M50.2 22L45.2 22L45 28.5C42 32 36.5 33.6 32 35C26 37 23.6 42.4 23.2 49C22.8 56 20.6 62 19 69C17.4 76 15.6 84 14 92C13.2 95 10.8 98 11 101.4C11.4 105.4 14.6 106.4 16.6 103.4C18.2 100.6 18.8 97 19.8 94C23.2 86 26.2 78 27.8 70C28.8 65 30 61 31 57.4C31.8 64 34 70 34.4 76C34.8 83 32.8 88 31.8 95C30.4 104 30.4 115 31.8 126C32.8 134 33.4 138 32.8 146C31.8 154 32 162 33.8 172C35 180 35.6 187 35.2 193C34.4 197 30.8 199.6 31.2 202.6C34 205.4 40.2 205.4 42.2 202.8C42.8 198 41.8 194 42.4 188C43.8 178 45.8 168 45.8 158C45.8 150 45.2 146 45.8 138C46.6 128 49 116 50.2 106Z';

/** What lies under the muscles: the head, and everything from the neck down. */
export const BODY_OUTLINE = [
  'M50 2.5C44.5 2.5 41.6 6.6 41.6 12C41.6 18.4 45.4 24 50 24C54.6 24 58.4 18.4 58.4 12C58.4 6.6 55.5 2.5 50 2.5Z',
  HALF_BODY,
  // A path of its own: in one path the two halves would cut each other out where they overlap.
  mirror(HALF_BODY, BODY.width),
];

const FOREARMS =
  'M22.4 72C19.8 75.6 17.8 82 16 91.4L18.8 92.4C22 85.4 25.4 78.6 26.6 71.8C25.2 73 23.8 73 22.4 72Z';

const HALVES: Record<BodySide, Record<string, string>> = {
  front: {
    TRAPS: 'M45 29.4C42.4 32.6 38 34 34.2 35.2L45.6 36.2Z',
    SIDE_DELTS: 'M31.4 36.6C26.6 38.2 24.6 43 24.2 48.8C24.4 51.4 25.6 53 27 53.2C28 52.8 28.5 51.8 28.6 50.8C27.6 46 28 40.6 31.4 36.6Z',
    FRONT_DELTS: 'M36.4 36.8C32.6 36.6 30.2 38.6 29.2 42C28.6 45.2 28.9 48.2 29.7 50.4C32.2 47.4 34.6 42.4 36.4 36.8Z',
    CHEST: 'M49.2 38.2C45 36.8 40.6 36.9 37.6 37.6C35.4 42.4 33.2 47.4 30.9 51.4C33.4 57 42.4 58.4 49.2 54.6Z',
    BICEPS: 'M28.6 54.4C25.8 55.4 24.1 57.6 23.6 61C22.7 65 22.4 68 23.2 70.6C25.4 71.4 27 69.2 27.8 66C29 62 29.9 57.4 28.6 54.4Z',
    FOREARMS,
    OBLIQUES: 'M39.8 59.4C37 59 34 58 32.3 56.2C33 63 35.2 70 35.5 76C35.7 81 35 85 34.3 88.4C37 88.6 39.6 90.2 41.6 91.8C39.8 81 39.4 69.6 39.8 59.4Z',
    ABS: 'M49.2 57.2C46.2 58.8 43.4 59.4 41.2 59.5C40.9 69 41.2 78.4 42.6 86.4C44 91.4 46.8 95.6 49.2 97.8Z',
    QUADS: 'M33.2 93.6C31.8 104 31.9 116 33.3 127C34.3 133.4 36.8 136.4 39.4 135.8C42.6 135.2 44.4 131.4 44.8 126C45.2 118.6 43.2 108.4 40.2 101.2C38.2 97 35.8 94.4 33.2 93.6Z',
    ADDUCTORS: 'M41.4 98.6C44 101.8 46.8 103.4 49.2 104C48.6 112 47.4 120 46.2 127C45.9 118 44.6 107.4 41.4 98.6Z',
    CALVES: 'M33.9 145.6C32.8 154 33 162 34.7 170.4C36.2 163.6 36.2 153.4 33.9 145.6ZM44.2 145.6C42.4 152.8 42 161.4 42.8 168.4C44.4 161.6 45 153 44.2 145.6Z',
  },
  back: {
    TRAPS: 'M49.2 25.4L46 28.6C44.4 32 39.8 34 35.4 35.4C40.4 38 44.4 42 46.4 48L49.2 61.4Z',
    SIDE_DELTS: 'M30.2 36.8C26.2 38.8 24.5 43.2 24.2 48.8C24.4 50.6 25 51.8 25.8 52.4C25.7 46.4 27 40.8 30.2 36.8Z',
    REAR_DELTS: 'M34.4 36.4C30 37.6 27.4 42.6 27 49.4C27 51.6 28 52 29.2 50.6C31.6 47 35.2 43 38.8 39.6C37.4 38.2 36 37 34.4 36.4Z',
    UPPER_BACK: 'M40.4 40.8C37 43.8 33.6 47.4 31.4 51C35 54.2 41 55.8 46.6 55.2L45.2 48.8C44.2 45.2 42.6 42.8 40.4 40.8Z',
    LATS: 'M30.9 52.8C31.6 59.2 33.6 66 35.2 72.8C39 75.8 42.8 79 45.8 82.8C47.6 77.6 48.2 70 47.8 62.8L46.9 57C41 57.6 35 56.2 30.9 52.8Z',
    LOWER_BACK: 'M49.2 66C49.2 73.6 48.4 80 46.8 86.2C43.2 81.4 39.4 78 35.7 75.2C36 80 35.4 84.4 34.6 88.2C40.2 88.4 45.8 91 49.2 95.2Z',
    TRICEPS: 'M27.9 54C25.2 54.8 23.8 57.4 23.2 61C22.3 65 21.8 68 22.6 70.6C25.2 71.6 27 69.2 27.8 66C29 62 29.8 57 27.9 54Z',
    FOREARMS,
    GLUTES: 'M34.1 89.8C32.3 94.2 31.8 99.2 32.2 104C35.2 109.4 43.2 110.2 49.2 105.6L49.2 97.4C45.6 92.4 40 89.8 34.1 89.8Z',
    HAMSTRINGS: 'M32.2 106.6C31.9 115 32.8 124 33.9 132C35.3 137.2 37 139.2 38.6 139.2C41.6 139.2 43.9 136.6 44.8 131C46.2 124 47.8 116 48.6 108.4C43 111.8 36.4 111 32.2 106.6Z',
    CALVES: 'M34.1 143C32.6 150 32.9 160.4 35.2 170.2C37.4 174.4 41.6 174 42.8 169.2C44.6 161 45.4 152 44.4 143.6C41.2 141 37.4 141 34.1 143Z',
  },
};

/** The muscles on one side of the body, each as one path for its left and its right half. */
export function musclesOn(side: BodySide): { muscle: string; d: string }[] {
  return Object.entries(HALVES[side]).map(([muscle, half]) => ({ muscle, d: bothSides(half) }));
}

/**
 * How strong a muscle is coloured, from 0 for no direct set to 4: in which quarter of the most sets any
 * muscle had its own lie. So a body says what got more than what, and not whether it was enough.
 */
export function strengthOf(sets: number, most: number): number {
  return sets <= 0 || most <= 0 ? 0 : Math.min(4, Math.ceil((sets / most) * 4));
}

/** How far from a muscle a finger may land, in the units of the box. */
const REACH = 7;

/**
 * The muscle at a point of the box, or the closest one within a finger's reach. Muscles are small on
 * a phone, so a touch next to one means it.
 */
export function muscleAt(side: BodySide, x: number, y: number): string | undefined {
  // Everything is mirrored, so only the left half has to be looked at.
  const at: Point = [x > BODY.width / 2 ? BODY.width - x : x, y];
  let nearest: { muscle: string; distance: number } | undefined;
  for (const [muscle, half] of Object.entries(HALVES[side])) {
    for (const outline of outlinesOf(half)) {
      if (contains(outline, at)) {
        return muscle;
      }
      for (const [px, py] of outline) {
        const distance = Math.hypot(px - at[0], py - at[1]);
        if (distance <= REACH && (!nearest || distance < nearest.distance)) {
          nearest = { muscle, distance };
        }
      }
    }
  }
  return nearest?.muscle;
}

type Point = [number, number];

/** A path of absolute `M`, `L`, `C` and `Z` as corners, a curve as a few of them. */
function outlinesOf(d: string): Point[][] {
  return d
    .split('Z')
    .filter(Boolean)
    .map((part) => {
      const points: Point[] = [];
      for (const [, command, rest] of part.matchAll(/([MLC])([^MLC]*)/g)) {
        const n = (rest.match(/-?\d*\.?\d+/g) ?? []).map(Number);
        if (command !== 'C') {
          points.push([n[0], n[1]]);
          continue;
        }
        for (let i = 0; i < n.length; i += 6) {
          const from = points[points.length - 1];
          for (const t of [0.25, 0.5, 0.75, 1]) {
            points.push([
              bezier(t, from[0], n[i], n[i + 2], n[i + 4]),
              bezier(t, from[1], n[i + 1], n[i + 3], n[i + 5]),
            ]);
          }
        }
      }
      return points;
    });
}

function bezier(t: number, a: number, b: number, c: number, d: number): number {
  const s = 1 - t;
  return s * s * s * a + 3 * s * s * t * b + 3 * s * t * t * c + t * t * t * d;
}

/** Whether a point is inside: a line to the right of it crosses the outline an odd number of times. */
function contains(outline: Point[], [x, y]: Point): boolean {
  let inside = false;
  outline.forEach(([ax, ay], index) => {
    const [bx, by] = outline[(index + 1) % outline.length];
    if (ay > y !== by > y && x < ((bx - ax) * (y - ay)) / (by - ay) + ax) {
      inside = !inside;
    }
  });
  return inside;
}
