import { burst, disc, mirror, polygon, sparkle, type Shape } from './shapes';

/**
 * The emblem of every rank: one shield that gains something with each rank. The first four carry
 * chevrons, from silver on it is a star, then wings, a gem, a crown, and rays behind the last.
 * A rank is found by the `id` the backend sends (`progression_rules`), and the material it is
 * named after gives the colours.
 *
 * The colours are the emblem's own, like the mark's: they are not tokens of the design system and
 * are the same in both themes, so every emblem has a dark edge for the light theme and a light
 * face for the dark one.
 */

type Material = {
  /** The rim of the shield. */
  edge: string;
  /** The left half of its face. */
  light: string;
  /** The right half. */
  base: string;
  /** What lies on the face: chevrons, the star. */
  mark: string;
};

type Design = Material & {
  /** A face in one tone and nothing on it: the shield before anything was earned. */
  plain?: boolean;
  chevrons?: number;
  star?: boolean;
  /** Two small stars above the large one. */
  companions?: boolean;
  gem?: boolean;
  /** Feathers on each side. */
  wings?: number;
  crown?: boolean;
  rays?: boolean;
};

// What the ornaments are made of, whatever the shield is.
const GOLD = '#f2b01e';
const GOLD_DARK = '#a8690a';
const GOLD_LIGHT = '#ffe08a';

const DESIGNS: Record<string, Design> = {
  novice: { edge: '#7c8794', light: '#dfe3e8', base: '#dfe3e8', mark: '#7c8794', plain: true },
  bronze: { edge: '#7a4319', light: '#dc9a5e', base: '#bf7636', mark: '#fff0dc', chevrons: 1 },
  iron: { edge: '#2b3138', light: '#77818d', base: '#59626d', mark: '#e6eaef', chevrons: 2 },
  steel: { edge: '#2f4a66', light: '#9fbbd4', base: '#7496b5', mark: '#f4f9fd', chevrons: 3 },
  silver: { edge: '#5d6773', light: '#f3f5f8', base: '#c5ccd5', mark: '#5d6773', star: true },
  gold: { edge: '#8f5a04', light: '#ffd96a', base: '#f2b01e', mark: '#fffaf0', star: true, wings: 2 },
  platinum: { edge: '#2f6f6c', light: '#e4fbf7', base: '#93d6cc', mark: '#2f6f6c', star: true, wings: 3 },
  diamond: { edge: '#1757a0', light: '#8fd8fb', base: '#4fb2ee', mark: '#ffffff', gem: true, wings: 3 },
  master: { edge: '#43239a', light: '#9775fa', base: '#7048e8', mark: '#ffffff', star: true, wings: 3, crown: true },
  champion: {
    edge: '#861a10',
    light: '#f47a55',
    base: '#d93a1f',
    mark: '#ffffff',
    star: true,
    companions: true,
    wings: 3,
    crown: true,
  },
  legend: {
    edge: GOLD_DARK,
    light: '#4a3a9c',
    base: '#2f2470',
    mark: GOLD_LIGHT,
    star: true,
    companions: true,
    crown: true,
    rays: true,
  },
};

/** The ranks that have an emblem of their own, from the lowest up. */
export const RANK_IDS = Object.keys(DESIGNS);

const SHIELD = 'M12 15Q32 8 52 15L52 33C52 46 43.5 54 32 60C20.5 54 12 46 12 33Z';
const FACE = 'M15 17.3Q32 11.4 49 17.3L49 33C49 44.2 41.5 51.2 32 56.5C22.5 51.2 15 44.2 15 33Z';
const FACE_LEFT = 'M15 17.3Q23.5 14.35 32 14.35L32 56.5C22.5 51.2 15 44.2 15 33Z';

// The left wing, from the top feather down. The right one is its mirror image.
const FEATHERS = [
  'M13 24C8 22 4.5 17 3.5 10C9 12.5 12.5 16.5 14.5 21Z',
  'M12.5 31.5C7 30.5 3 26 1.5 19.5C7.5 21.5 11 25 13.5 29Z',
  'M13.5 39C8.5 39 4.5 35.5 2.5 29.5C8 30.5 11.5 33 14.5 36.5Z',
];

const CROWN = 'M21 14.5L18.5 3.5L26 8.5L32 1.5L38 8.5L45.5 3.5L43 14.5Z';
const CROWN_BAND = 'M21 11.5L43 11.5L43 15L21 15Z';

/** One chevron pointing up, its tip at `y`. */
function chevron(y: number): string {
  return polygon([
    [32, y],
    [41, y + 6.5],
    [41, y + 11],
    [32, y + 4.5],
    [23, y + 11],
    [23, y + 6.5],
  ]);
}

const CHEVRONS: Record<number, number[]> = { 1: [27], 2: [22.5, 31], 3: [19, 27, 35] };

function draw(design: Design): Shape[] {
  const shapes: Shape[] = [];
  const add = (d: string, fill: string) => shapes.push({ d, fill });

  if (design.rays) {
    add(burst(32, 33, 31, 24, 12), GOLD);
  }
  for (const feather of FEATHERS.slice(0, design.wings ?? 0)) {
    add(feather, design.base);
    add(mirror(feather), design.base);
  }

  add(SHIELD, design.edge);
  add(FACE, design.base);
  if (!design.plain) {
    add(FACE_LEFT, design.light);
  }

  for (const y of CHEVRONS[design.chevrons ?? 0] ?? []) {
    add(chevron(y), design.mark);
  }
  if (design.star) {
    add(sparkle(32, design.companions ? 37 : 34, design.companions ? 23 : 27), design.mark);
  }
  if (design.companions) {
    add(sparkle(22.5, 22.5, 9), design.mark);
    add(sparkle(41.5, 22.5, 9), design.mark);
  }
  if (design.gem) {
    add(polygon([[26, 25], [38, 25], [44, 31], [32, 47], [20, 31]]), design.mark);
    add(polygon([[26, 25], [20, 31], [27.5, 31]]), '#c9ecff');
    add(polygon([[38, 25], [44, 31], [36.5, 31]]), '#a5dcfb');
    add(polygon([[27.5, 31], [36.5, 31], [32, 47]]), '#d9f2ff');
    add(polygon([[36.5, 31], [44, 31], [32, 47]]), '#a5dcfb');
  }

  if (design.crown) {
    add(CROWN, GOLD);
    add(CROWN_BAND, GOLD_DARK);
    add(disc(32, 8, 1.6), design.rays ? design.light : design.base);
  }
  return shapes;
}

/**
 * The emblem of a rank. A rank this build has never seen (the rules can name new ones) gets the
 * plain shield.
 */
export function rankArt(id: string): Shape[] {
  return draw(DESIGNS[id] ?? DESIGNS.novice);
}

/** The same emblem without its colours: the rank is still to be reached. */
export function dullRankArt(id: string): Shape[] {
  return rankArt(id).map((shape) => ({ ...shape, fill: grey(shape.fill) }));
}

/** A colour as the grey that is as light as it is. */
export function grey(colour: string): string {
  const [red, green, blue] = [1, 3, 5].map((at) => parseInt(colour.slice(at, at + 2), 16));
  const light = Math.round(0.299 * red + 0.587 * green + 0.114 * blue)
    .toString(16)
    .padStart(2, '0');
  return `#${light}${light}${light}`;
}
