import { disc, mirror, polygon, sparkle, type Shape } from './shapes';

/**
 * The drawn avatars: who a player is shown by when they have no picture of their own. Each is the
 * head of an animal, put together from a few filled shapes on a ground of one colour, in the
 * 64-unit box of `shapes.ts`. The whole box is drawn; the app cuts the disc out of it.
 *
 * The backend keeps the avatar a player chose by its `id`, so an id is never changed or given to
 * another drawing. Like the emblems, the colours are the drawing's own and the same in both themes.
 */

export type Avatar = { id: string; name: string; ground: string; shapes: Shape[] };

const INK = '#1d2126';
const WHITE = '#ffffff';

/** The same shape on both sides of the head. */
function pair(d: string, fill: string): Shape[] {
  return [
    { d, fill },
    { d: mirror(d), fill },
  ];
}

/** Two discs at the same height, `apart` from the middle. */
function discs(apart: number, y: number, r: number, fill: string): Shape[] {
  return [
    { d: disc(32 - apart, y, r), fill },
    { d: disc(32 + apart, y, r), fill },
  ];
}

/** Eyes with a light in them, looking straight ahead. */
function eyes(apart: number, y: number, r = 2.9): Shape[] {
  return [
    ...discs(apart, y, r, INK),
    { d: disc(32 - apart + r * 0.35, y - r * 0.35, r * 0.34), fill: WHITE },
    { d: disc(32 + apart + r * 0.35, y - r * 0.35, r * 0.34), fill: WHITE },
  ];
}

/** An oval, as four curves. */
function oval(cx: number, cy: number, rx: number, ry: number): string {
  const kx = rx * 0.5523;
  const ky = ry * 0.5523;
  return (
    `M${cx - rx} ${cy}C${cx - rx} ${cy - ky} ${cx - kx} ${cy - ry} ${cx} ${cy - ry}` +
    `C${cx + kx} ${cy - ry} ${cx + rx} ${cy - ky} ${cx + rx} ${cy}` +
    `C${cx + rx} ${cy + ky} ${cx + kx} ${cy + ry} ${cx} ${cy + ry}` +
    `C${cx - kx} ${cy + ry} ${cx - rx} ${cy + ky} ${cx - rx} ${cy}Z`
  );
}

/** A small rounded nose, wide at the top. */
const NOSE = 'M27.5 40Q32 37.5 36.5 40Q36 44 32 45.5Q28 44 27.5 40Z';

export const AVATARS: Avatar[] = [
  {
    id: 'fox',
    name: 'Fox',
    ground: '#bfe3ee',
    shapes: [
      ...pair('M13 10L29 22L14 34Z', '#d9621e'),
      ...pair('M16 16L25 23L16.5 29Z', '#4a2413'),
      { d: 'M32 16C46 16 53 25 53 33C53 43 41 51 32 57C23 51 11 43 11 33C11 25 18 16 32 16Z', fill: '#f07c2e' },
      ...pair('M11 33C17 33 25 36 32 46L32 57C23 51 11 43 11 33Z', WHITE),
      ...eyes(9, 34),
      { d: 'M27.5 49Q32 46.5 36.5 49Q36 53.5 32 55.5Q28 53.5 27.5 49Z', fill: INK },
    ],
  },
  {
    id: 'bear',
    name: 'Bear',
    ground: '#ffd9a0',
    shapes: [
      ...discs(16, 19, 8, '#7b4a2a'),
      ...discs(16, 19, 4.2, '#c58d60'),
      { d: oval(32, 36, 22, 20.5), fill: '#8d5732' },
      { d: oval(32, 44, 11, 8.5), fill: '#e8c6a0' },
      ...eyes(9.5, 32),
      { d: NOSE, fill: INK },
      { d: oval(32, 49, 3.2, 1.4), fill: '#8a4a3a' },
    ],
  },
  {
    id: 'wolf',
    name: 'Wolf',
    ground: '#c9c4f2',
    shapes: [
      ...pair('M15 6L28 21L12 33Z', '#4d5966'),
      ...pair('M17 13L24 21.5L15.5 27.5Z', '#222a33'),
      { d: 'M32 15C44 15 53 23 54 34L47 45L40 47L32 59L24 47L17 45L10 34C11 23 20 15 32 15Z', fill: '#7b8896' },
      { d: 'M32 24C38 30 47 31 54 34L47 45L40 47L32 59L24 47L17 45L10 34C17 31 26 30 32 24Z', fill: '#e9edf1' },
      ...eyes(9, 34.5, 2.6),
      { d: 'M27.5 49Q32 46.5 36.5 49Q36 53.5 32 55.5Q28 53.5 27.5 49Z', fill: INK },
    ],
  },
  {
    id: 'owl',
    name: 'Owl',
    ground: '#b5dcc0',
    shapes: [
      ...pair('M12 10L30 18L14 30Z', '#5b3d2a'),
      { d: oval(32, 36, 21.5, 22), fill: '#7c563b' },
      { d: oval(32, 49, 12, 9), fill: '#d9b892' },
      ...discs(9.5, 31, 10.5, '#f5e4c8'),
      ...discs(9.5, 31, 6.4, '#f5b51e'),
      ...discs(9.5, 31, 3.6, INK),
      { d: disc(23.8, 29.6, 1.2), fill: WHITE },
      { d: disc(42.8, 29.6, 1.2), fill: WHITE },
      { d: polygon([[28.5, 36.5], [35.5, 36.5], [32, 44]]), fill: '#e8871e' },
    ],
  },
  {
    id: 'lion',
    name: 'Lion',
    ground: '#f9c7b8',
    shapes: [
      ...[0, 1, 2, 3, 4, 5, 6, 7, 8, 9].map((step) => {
        const angle = (Math.PI * 2 * step) / 10 - Math.PI / 2;
        return { d: disc(32 + 18 * Math.cos(angle), 34 + 18 * Math.sin(angle), 9.5), fill: '#a8501a' };
      }),
      ...discs(13, 20.5, 5, '#f0b13c'),
      { d: oval(32, 35, 17, 17), fill: '#f7c252' },
      { d: oval(32, 42.5, 8.5, 6.8), fill: '#fdeccb' },
      ...eyes(7.5, 32, 2.6),
      { d: 'M28 38.5Q32 36.2 36 38.5Q35.5 42 32 43.5Q28.5 42 28 38.5Z', fill: '#7a2e16' },
    ],
  },
  {
    id: 'panda',
    name: 'Panda',
    ground: '#c7e79b',
    shapes: [
      ...discs(17, 18, 8.5, INK),
      { d: oval(32, 36, 22, 20.5), fill: '#fbfcfd' },
      ...pair('M17 35C16 29 21 25.5 25.5 27C29 28.5 28.5 34 25.5 37.5C22.5 41 17.8 40 17 35Z', INK),
      ...discs(8.8, 33, 2.7, WHITE),
      ...discs(8.4, 33.3, 1.5, INK),
      { d: 'M28 42.5Q32 40.2 36 42.5Q35.5 46 32 47.2Q28.5 46 28 42.5Z', fill: INK },
      { d: oval(32, 50.5, 3, 1.2), fill: '#c9737b' },
    ],
  },
  {
    id: 'frog',
    name: 'Frog',
    ground: '#ffd3e4',
    shapes: [
      ...discs(13, 19.5, 9.5, '#3f9d4a'),
      { d: oval(32, 37, 23.5, 18.5), fill: '#54b85f' },
      ...discs(13, 19.5, 6.4, WHITE),
      ...discs(13, 20, 3.6, INK),
      { d: 'M15 39Q32 53 49 39Q46 51.5 32 51.5Q18 51.5 15 39Z', fill: '#1f6b34' },
      { d: 'M23 49Q32 44.5 41 49Q37 51.5 32 51.5Q27 51.5 23 49Z', fill: '#f2808c' },
      ...discs(4, 33, 1.1, '#1f6b34'),
      ...discs(18.5, 36.5, 2.8, '#9fe08a'),
    ],
  },
  {
    id: 'shark',
    name: 'Shark',
    ground: '#a9d9ff',
    shapes: [
      { d: 'M32 3C35 10 39 14 41 22L23 22C25 14 29 10 32 3Z', fill: '#3f5f80' },
      { d: 'M32 14C47 14 55 27 55 39C55 50 45 57 32 57C19 57 9 50 9 39C9 27 17 14 32 14Z', fill: '#5c81a6' },
      { d: 'M12 41C20 34 44 34 52 41C51 51 43 57 32 57C21 57 13 51 12 41Z', fill: '#f1f6fa' },
      { d: 'M17 43Q32 37.5 47 43Q44 52.5 32 52.5Q20 52.5 17 43Z', fill: '#8e2436' },
      ...[20.5, 26.2, 31.9, 37.6].map((x) => ({
        d: polygon([[x, 42], [x + 5.6, 42], [x + 2.8, 47.2]]),
        fill: WHITE,
      })),
      ...eyes(13, 30, 2.8),
    ],
  },
  {
    id: 'bull',
    name: 'Bull',
    ground: '#ffdf85',
    shapes: [
      ...pair('M22 19C14 20 7 15 7 5C11 11 18 11 25 14Z', '#f3ead8'),
      ...pair('M18 22C12 20 7 23 5.5 28C11 31 16 29.5 19 27Z', '#6b2d22'),
      { d: 'M32 13C43 13 48 21 47 31C46 40 45 47 42 52Q32 61 22 52C19 47 18 40 17 31C16 21 21 13 32 13Z', fill: '#8e3f30' },
      { d: oval(32, 47.5, 12.5, 9.5), fill: '#e7b5a0' },
      ...discs(5, 46.5, 2, '#5a2318'),
      { d: 'M26.5 50.5C27 58 37 58 37.5 50.5L35 50.5C35 54.6 29 54.6 29 50.5Z', fill: '#f2b01e' },
      ...eyes(8.5, 30),
      { d: polygon([[32, 14], [37, 22], [32, 28], [27, 22]]), fill: '#5a2318' },
    ],
  },
  {
    id: 'gorilla',
    name: 'Gorilla',
    ground: '#bfead9',
    shapes: [
      ...discs(21.5, 34, 5.5, '#2c3138'),
      { d: 'M32 6C47 6 54 19 53 33C52 48 44 58 32 58C20 58 12 48 11 33C10 19 17 6 32 6Z', fill: '#3a4149' },
      { d: 'M32 25C36 20 47 21 47 30C47 35 45 37 46 43C46 51 40 55 32 55C24 55 18 51 18 43C19 37 17 35 17 30C17 21 28 20 32 25Z', fill: '#8b8f96' },
      ...eyes(8, 30.5, 2.7),
      ...discs(3.6, 40.5, 1.9, INK),
      { d: 'M23 47.5Q32 51.5 41 47.5Q38 51.8 32 51.8Q26 51.8 23 47.5Z', fill: INK },
    ],
  },
  {
    id: 'cat',
    name: 'Cat',
    ground: '#ffc9c2',
    shapes: [
      ...pair('M12 8L29 19L13 33Z', '#343a46'),
      ...pair('M15.5 14.5L24 20L16 27Z', '#f39aa5'),
      { d: oval(32, 36, 22, 19.5), fill: '#414958' },
      ...discs(9.5, 33.5, 5.4, '#b8e05a'),
      { d: oval(22.5, 33.5, 1.7, 4.6), fill: INK },
      { d: oval(41.5, 33.5, 1.7, 4.6), fill: INK },
      { d: oval(32, 45, 8, 5.4), fill: '#eef1f4' },
      { d: polygon([[29, 41], [35, 41], [32, 44.6]]), fill: '#f2808c' },
    ],
  },
  {
    id: 'dragon',
    name: 'Dragon',
    ground: '#ffcf9e',
    shapes: [
      ...pair('M22 20C15 17 12 10 13 3C17 9 23 10 28 14Z', '#f7d774'),
      ...pair('M16 26L4 22L10 32L5 40L16 38Z', '#1d7a6c'),
      { d: 'M32 11C44 11 51 20 50 31C49 39 46 43 44 49Q40 58 32 58Q24 58 20 49C18 43 15 39 14 31C13 20 20 11 32 11Z', fill: '#2ea893' },
      { d: polygon([[32, 8], [36, 15], [32, 21], [28, 15]]), fill: '#f7d774' },
      { d: oval(32, 48, 11, 8.5), fill: '#9fe6cf' },
      ...discs(4, 45.5, 1.7, '#136052'),
      ...discs(8.8, 31, 5, '#ffe27a'),
      { d: oval(23.2, 31, 1.5, 4.2), fill: INK },
      { d: oval(40.8, 31, 1.5, 4.2), fill: INK },
      { d: sparkle(32, 27, 7), fill: '#f7d774' },
    ],
  },
];

/**
 * The avatar of a player: the one they chose, or else one picked by their id, so that somebody who
 * has chosen nothing is the same animal on every phone. A name this build has no drawing for counts
 * as no choice.
 */
export function avatarOf(id: string | undefined, userId: string): Avatar {
  const chosen = AVATARS.find((avatar) => avatar.id === id);
  if (chosen) {
    return chosen;
  }
  let hash = 0;
  for (let i = 0; i < userId.length; i++) {
    hash = (hash * 31 + userId.charCodeAt(i)) % 1_000_003;
  }
  return AVATARS[hash % AVATARS.length];
}
