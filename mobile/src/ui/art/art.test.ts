// The ranks are data of the backend. The rules its tests run on are the ones in force.
import rules from '../../../../backend/src/test/resources/progression/rules.json';

import { MUSCLES } from '@/records/analysis';

import { AVATARS, avatarOf } from './avatars';
import { badgeColours } from './badges';
import { BODY, BODY_OUTLINE, muscleAt, musclesOn, strengthOf } from './body';
import { GLYPHS } from './glyphs';
import { RANK_CARD_IDS, rankCard, starsAt } from './rank-cards';
import { dullRankArt, grey, RANK_IDS, rankArt } from './ranks';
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

/** How far apart two colours are in lightness, as the accessibility guidelines count it. */
function contrast(one: string, other: string): number {
  const light = (colour: string) => {
    const [r, g, b] = [1, 3, 5]
      .map((at) => parseInt(colour.slice(at, at + 2), 16) / 255)
      .map((part) => (part <= 0.03928 ? part / 12.92 : ((part + 0.055) / 1.055) ** 2.4));
    return 0.2126 * r + 0.7152 * g + 0.0722 * b;
  };
  const [dark, bright] = [light(one), light(other)].sort((a, b) => a - b);
  return (bright + 0.05) / (dark + 0.05);
}

describe('rank cards', () => {
  it('has a card for every rank but the first, which is plain, and none it does not know', () => {
    expect(RANK_CARD_IDS).toEqual(RANK_IDS.slice(1));
    expect(rankCard('novice', 1)).toBeUndefined();
    expect(rankCard('a-rank-of-next-year', 300)).toBeUndefined();
  });

  it('gains a star at level 100 and every 25 levels after, five in all', () => {
    expect([99, 100, 124, 125, 150, 175, 200, 999].map(starsAt)).toEqual([0, 1, 1, 2, 3, 4, 5, 5]);
  });

  it('can be read: every text on every part of its surface', () => {
    const cards = [
      ...RANK_CARD_IDS.map((id) => rankCard(id, 1)),
      ...[100, 125, 150, 175, 200].map((level) => rankCard('legend', level)),
    ];
    expect(new Set(cards.map((card) => JSON.stringify(card?.surface))).size).toBe(cards.length);
    for (const card of cards) {
      for (const ground of card?.surface ?? []) {
        expect(contrast(card!.text, ground)).toBeGreaterThanOrEqual(4.5);
        expect(contrast(card!.quiet, ground)).toBeGreaterThanOrEqual(4.5);
      }
      expect(contrast(card!.bar, card!.track)).toBeGreaterThanOrEqual(3);
    }
  });
});

describe('a rank that is not reached', () => {
  it('is drawn without colour', () => {
    expect(grey('#ffffff')).toBe('#ffffff');
    expect(dullRankArt('gold').every(({ fill }) => fill.slice(1, 3) === fill.slice(3, 5))).toBe(true);
    expect(dullRankArt('gold')).toHaveLength(rankArt('gold').length);
  });
});

describe('avatars', () => {
  it('are found by the name the backend keeps', () => {
    expect(new Set(AVATARS.map(({ id }) => id)).size).toBe(AVATARS.length);
    for (const { id } of AVATARS) {
      expect(id).toMatch(/^[a-z0-9-]{1,30}$/);
      expect(avatarOf(id, 'anybody').id).toBe(id);
    }
  });

  it('give somebody who chose none the same one every time, and not everybody the same', () => {
    const users = Array.from({ length: 40 }, (_, index) => `019ab000-0000-7000-8000-0000000000${index + 10}`);
    expect(avatarOf(undefined, users[0])).toBe(avatarOf('an-avatar-of-next-year', users[0]));
    expect(new Set(users.map((user) => avatarOf(undefined, user).id)).size).toBeGreaterThan(5);
  });
});

describe('the body', () => {
  const muscles = [...musclesOn('front'), ...musclesOn('back')];

  it('shows every muscle the analysis counts, on one side or both', () => {
    const drawn = new Set(muscles.map((one) => one.muscle));
    expect([...drawn].sort()).toEqual(Object.keys(MUSCLES).sort());
  });

  it('stays inside its box', () => {
    for (const d of [...BODY_OUTLINE, ...muscles.map((one) => one.d)]) {
      numbers(d).forEach((value, index) => {
        expect(value).toBeGreaterThanOrEqual(0);
        expect(value).toBeLessThanOrEqual(index % 2 === 0 ? BODY.width : BODY.height);
      });
    }
  });

  it('finds the muscle under a finger, on either half, and the one next to it', () => {
    expect(muscleAt('front', 40, 46)).toBe('CHEST');
    expect(muscleAt('front', 60, 46)).toBe('CHEST');
    expect(muscleAt('back', 40, 120)).toBe('HAMSTRINGS');
    // Just off the outer edge of the thigh.
    expect(muscleAt('front', 29, 116)).toBe('QUADS');
    expect(muscleAt('front', 50, 12)).toBeUndefined();
    expect(muscleAt('front', 2, 2)).toBeUndefined();
  });

  it('is coloured by the muscle with the most sets', () => {
    expect([0, 1, 5, 6, 11, 16, 20].map((sets) => strengthOf(sets, 20))).toEqual([
      0, 1, 1, 2, 3, 4, 4,
    ]);
    expect(strengthOf(0, 0)).toBe(0);
  });
});
