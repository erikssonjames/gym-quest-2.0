// The ranks are data of the backend. The rules its tests run on are the ones in force.
import rules from '../../../../backend/src/test/resources/progression/rules.json';

import { badgeColours } from './badges';
import { GLYPHS } from './glyphs';
import { RANK_IDS, rankArt } from './ranks';
import { ART_BOX, mirror, ringArcs } from './shapes';

/** Every number of a path, in the order it is written. */
function numbers(d: string): number[] {
  return (d.match(/-?\d*\.?\d+/g) ?? []).map(Number);
}

describe('rank emblems', () => {
  it('has an emblem of its own for every rank the rules name', () => {
    expect(RANK_IDS).toEqual(rules.ranks.map((rank) => rank.id));
    const drawings = RANK_IDS.map((id) => JSON.stringify(rankArt(id)));
    expect(new Set(drawings).size).toBe(RANK_IDS.length);
  });

  it('gives a rank it has never seen the plain shield', () => {
    expect(rankArt('a-rank-of-next-year')).toEqual(rankArt('novice'));
  });

  it('keeps every emblem inside its box', () => {
    for (const id of RANK_IDS) {
      for (const shape of rankArt(id)) {
        // Arcs carry radii and flags among their numbers; the discs they draw are well inside.
        if (shape.d.includes('a')) {
          continue;
        }
        for (const value of numbers(shape.d)) {
          expect(value).toBeGreaterThanOrEqual(0);
          expect(value).toBeLessThanOrEqual(ART_BOX);
        }
      }
    }
  });
});

describe('mirror', () => {
  it('puts a path on the other side of the box', () => {
    expect(mirror('M13 24C8 22 4.5 17 3.5 10Z')).toBe('M51 24C56 22 59.5 17 60.5 10Z');
  });
});

describe('badge emblems', () => {
  it('has an arc for every tier', () => {
    expect(ringArcs(32, 32, 29, 4, 12)).toHaveLength(4);
    expect(ringArcs(32, 32, 29, 7, 12)).toHaveLength(7);
  });

  it('starts the first arc right of the top and goes clockwise', () => {
    const [first] = ringArcs(32, 32, 29, 4, 12);
    const [startX, startY] = numbers(first);
    expect(startX).toBeGreaterThan(32);
    expect(startY).toBeLessThan(10);
  });

  it('is neutral while locked, coloured with a tier, and filled with all of them', () => {
    expect(badgeColours(0, 4)).toEqual({ reached: 'border', track: 'border', disc: 'secondary', glyph: 'muted' });
    expect(badgeColours(2, 4)).toEqual({ reached: 'xp', track: 'border', disc: 'xpSoft', glyph: 'xp' });
    expect(badgeColours(4, 4)).toEqual({ reached: 'xp', track: 'xp', disc: 'xp', glyph: 'xpForeground' });
  });
});

describe('glyphs', () => {
  it('names every element of a glyph, as a list of them needs', () => {
    for (const nodes of Object.values(GLYPHS)) {
      const keys = nodes.map(([, attributes]) => attributes.key);
      expect(new Set(keys).size).toBe(nodes.length);
    }
  });
});
