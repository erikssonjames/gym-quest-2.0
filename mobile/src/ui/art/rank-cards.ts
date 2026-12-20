import { burst, polygon, sparkle } from './shapes';

/**
 * What the level card looks like at every rank. It starts as a plain card of the design system and
 * turns into the material the rank is named after: a chevron or two on metal, then rays, facets and
 * stars, so a player can see from across the room how far somebody has come. Past the last rank
 * the card goes on changing: a star for every 25 levels, each with a night sky of its own.
 *
 * Like the emblems, the cards keep their own colours in both themes. Every card is a surface with
 * its own text colours on it, and `art.test.ts` checks that each can be read.
 */

/** The box the pattern of a card is drawn in. The card shows the right end of it when narrower. */
export const CARD_BOX = { width: 360, height: 180 } as const;

/** Something drawn on the card behind its content. */
export type CardShape = { d: string; fill: string; opacity: number };

export type RankCard = {
  scene?: { id: string; source: number };
  /** The surface, from the top left corner to the bottom right. */
  surface: string[];
  /** The edge of the card, from top to bottom: lit from above. */
  edge: [string, string];
  /** How thick the edge is. The higher ranks have a frame. */
  edgeWidth: number;
  /** The main text, and the quieter text under it. */
  text: string;
  quiet: string;
  /** The bar of progress, and the groove it runs in. */
  bar: string;
  track: string;
  pattern: CardShape[];
  /** A light crosses the card now and then. */
  sheen: boolean;
};

const { width: W, height: H } = CARD_BOX;

/** Broad chevrons at the right end, as on the shield of the rank. */
function chevrons(count: number, fill: string, opacity: number): CardShape[] {
  return Array.from({ length: count }, (_, index) => {
    const y = 28 + index * 40;
    return {
      d: polygon([
        [W - 92, y],
        [W - 10, y + 54],
        [W - 10, y + 80],
        [W - 92, y + 26],
        [W - 174, y + 80],
        [W - 174, y + 54],
      ]),
      fill,
      opacity,
    };
  });
}

/** Slanted bands of light, as on brushed metal. */
function bands(fill: string, opacity: number, places: [number, number][]): CardShape[] {
  return places.map(([x, width]) => ({
    d: polygon([
      [x, 0],
      [x + width, 0],
      [x + width - 90, H],
      [x - 90, H],
    ]),
    fill,
    opacity,
  }));
}

/** Rays out of the emblem, which sits at the left. */
function rays(fill: string, opacity: number, points: number): CardShape[] {
  return [{ d: burst(52, 56, 420, 10, points), fill, opacity }];
}

function stars(fill: string, places: [number, number, number, number][]): CardShape[] {
  return places.map(([x, y, size, opacity]) => ({ d: sparkle(x, y, size), fill, opacity }));
}

/** The cut faces of a stone, from the top right corner. */
function facets(light: string, dark: string): CardShape[] {
  return [
    { d: polygon([[W, 0], [W - 150, 0], [W - 96, 62]]), fill: light, opacity: 0.2 },
    { d: polygon([[W, 0], [W - 96, 62], [W, 96]]), fill: light, opacity: 0.1 },
    { d: polygon([[W - 150, 0], [W - 96, 62], [W - 210, 84]]), fill: light, opacity: 0.08 },
    { d: polygon([[W, 96], [W - 96, 62], [W - 120, H], [W, H]]), fill: dark, opacity: 0.16 },
    { d: polygon([[W - 210, 84], [W - 96, 62], [W - 120, H]]), fill: light, opacity: 0.13 },
    { d: polygon([[W - 210, 84], [W - 120, H], [W - 262, H]]), fill: dark, opacity: 0.1 },
  ];
}

const SKY: [number, number, number, number][] = [
  [W - 24, 24, 16, 0.9],
  [W - 70, 14, 8, 0.6],
  [W - 120, 34, 11, 0.5],
  [W - 12, 82, 9, 0.5],
  [W - 92, 78, 7, 0.45],
  [W - 180, 18, 7, 0.45],
  [W - 48, 150, 10, 0.35],
  [W - 210, 160, 8, 0.3],
  [W - 290, 168, 9, 0.3],
];

const CARDS: Record<string, RankCard> = {
  bronze: {
    surface: ['#7a4420', '#4a2611'],
    edge: ['#dc9a5e', '#7a4319'],
    edgeWidth: 1.5,
    text: '#fff3e6',
    quiet: '#f0cfae',
    bar: '#f0a868',
    track: '#331a0b',
    pattern: chevrons(1, '#ffc08a', 0.13),
    sheen: false,
  },
  iron: {
    surface: ['#4d5762', '#262c33'],
    edge: ['#97a3b0', '#3b444e'],
    edgeWidth: 1.5,
    text: '#f4f6f8',
    quiet: '#cbd3db',
    bar: '#c3ccd6',
    track: '#171b20',
    pattern: chevrons(2, '#dfe6ee', 0.1),
    sheen: false,
  },
  steel: {
    surface: ['#3d6288', '#1b3148'],
    edge: ['#a9c9e4', '#2f4a66'],
    edgeWidth: 1.5,
    text: '#f2f8fd',
    quiet: '#cbe1f3',
    bar: '#9fd0f5',
    track: '#10202f',
    pattern: chevrons(3, '#cfe6fa', 0.1),
    sheen: false,
  },
  silver: {
    surface: ['#f6f8fa', '#c9d0d8', '#e6eaee', '#b9c1ca'],
    edge: ['#ffffff', '#7e8a97'],
    edgeWidth: 2,
    text: '#1f262e',
    quiet: '#3b4550',
    bar: '#3f4a56',
    track: '#98a3af',
    pattern: bands('#ffffff', 0.45, [[150, 26], [196, 8], [300, 44], [364, 10]]),
    sheen: false,
  },
  gold: {
    surface: ['#ffe28a', '#f3b62b', '#ffd35c', '#dc9614'],
    edge: ['#fff4cf', '#a8690a'],
    edgeWidth: 2,
    text: '#3a2300',
    quiet: '#4f3000',
    bar: '#6b3f00',
    track: '#c98f1c',
    pattern: rays('#fffaf0', 0.22, 18),
    sheen: true,
  },
  platinum: {
    surface: ['#f1fffc', '#a9e0d7', '#dff8f3', '#8accc1'],
    edge: ['#ffffff', '#2f8f86'],
    edgeWidth: 2,
    text: '#0c3532',
    quiet: '#17504b',
    bar: '#17706a',
    track: '#8fcdc4',
    pattern: [
      ...rays('#ffffff', 0.3, 24),
      ...stars('#ffffff', [[W - 26, 26, 22, 0.95], [W - 64, 52, 11, 0.8], [W - 18, 150, 12, 0.7]]),
    ],
    sheen: true,
  },
  diamond: {
    surface: ['#1a66b5', '#0f4d96', '#0b2f66'],
    edge: ['#d9f4ff', '#3fa3e8'],
    edgeWidth: 2,
    text: '#ffffff',
    quiet: '#def0ff',
    bar: '#9fe4ff',
    track: '#08244f',
    pattern: [
      ...facets('#d9f2ff', '#03122c'),
      ...stars('#ffffff', [[W - 148, 22, 13, 0.9], [W - 22, 22, 10, 0.8], [W - 206, 84, 10, 0.7]]),
    ],
    sheen: true,
  },
  master: {
    surface: ['#6a3ddb', '#4b24b0', '#2a1170'],
    edge: ['#ffe08a', '#b98cff'],
    edgeWidth: 2.5,
    text: '#ffffff',
    quiet: '#ece4ff',
    bar: '#ffd75e',
    track: '#1d0b52',
    pattern: [...rays('#cbb4ff', 0.13, 16), ...stars('#ffe9ad', SKY.slice(0, 5))],
    sheen: true,
  },
  champion: {
    surface: ['#c02c14', '#8c1a10', '#3d0a0a'],
    edge: ['#ffe08a', '#ff7a45'],
    edgeWidth: 2.5,
    text: '#ffffff',
    quiet: '#ffe6dc',
    bar: '#ffc94d',
    track: '#2b0505',
    pattern: [
      ...bands('#ffb07a', 0.14, [[180, 34], [250, 70], [372, 30]]),
      ...rays('#ffd8a8', 0.1, 14),
      ...stars('#ffe9ad', SKY.slice(0, 6)),
    ],
    sheen: true,
  },
  legend: {
    surface: ['#3c2f96', '#1a1450', '#0c0a2b'],
    edge: ['#ffe9a8', '#d99a1c'],
    edgeWidth: 3,
    text: '#fff6d8',
    quiet: '#dcd3ff',
    bar: '#ffce4a',
    track: '#070518',
    pattern: [...rays('#ffd75e', 0.13, 20), ...stars('#ffe9ad', SKY)],
    sheen: true,
  },
};

/** The level the first star beyond the last rank is at, how far apart they are, and how many there are. */
export const FIRST_STAR = 100;
export const STAR_EVERY = 25;
export const STARS = 5;

// The surface of a legend's card with each star. The fifth, at level 200, is every colour at once.
const BEYOND: Pick<RankCard, 'surface' | 'edge' | 'bar' | 'track'>[] = [
  { surface: ['#105a7a', '#123a6b', '#0a1030'], edge: ['#ffe9a8', '#2fc3e0'], bar: '#6fe6f5', track: '#050a1e' },
  { surface: ['#0f6e55', '#0d4450', '#08162c'], edge: ['#ffe9a8', '#35d69c'], bar: '#7af0c0', track: '#040d18' },
  { surface: ['#8a1f74', '#4f1668', '#170a33'], edge: ['#ffe9a8', '#f06ad0'], bar: '#ff9be6', track: '#0f0524' },
  { surface: ['#8f2a12', '#5c1038', '#1c0724'], edge: ['#fff3c4', '#ff9a3d'], bar: '#ffc46b', track: '#140418' },
  {
    surface: ['#0e5f86', '#3d32a6', '#8a1f84', '#9a2a3a', '#6a3a08'],
    edge: ['#ffffff', '#ffd75e'],
    bar: '#ffffff',
    track: '#0c0718',
  },
];

/** How many stars a level has earned beyond the last rank. */
export function starsAt(level: number): number {
  return level < FIRST_STAR ? 0 : Math.min(STARS, 1 + Math.floor((level - FIRST_STAR) / STAR_EVERY));
}

/** The ranks that have a card of their own, from the lowest up. The first rank has the plain card. */
export const RANK_CARD_IDS = Object.keys(CARDS);

/**
 * The card of a player, by their rank and level, or nothing for the plain card: that is what the
 * first rank has, and a rank this build has never seen.
 */
export function rankCard(rankId: string, level: number): RankCard | undefined {
  const card = CARDS[rankId];
  const stars = starsAt(level);
  if (!card || stars === 0 || rankId !== 'legend') {
    return card;
  }
  return { ...card, ...BEYOND[stars - 1], text: '#ffffff', quiet: '#f1ebff' };
}
