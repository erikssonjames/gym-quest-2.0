/**
 * The emblem of a badge: the glyph of what it counts on a disc, inside a ring with one arc per
 * tier. The arcs of the tiers reached are filled, so the emblem says how far the badge is without
 * a number. Tiers keep to one colour, because a badge has any number of them.
 */

/** The measures of the emblem, in the 64-unit box of `shapes.ts`. */
export const BADGE_RING = {
  /** The radius of the ring of tiers, and how thick it is drawn. */
  radius: 29,
  width: 4,
  /** The gap between two tiers, in degrees. */
  gap: 12,
  /** The radius of the disc in the middle. */
  disc: 23,
  /** How wide the glyph is drawn on it. */
  glyph: 26,
} as const;

/** A colour of the design system the emblem is drawn in, by the role it has there. */
export type BadgeColour = 'xp' | 'xpSoft' | 'xpForeground' | 'secondary' | 'border' | 'muted';

/**
 * What an emblem is coloured with. Locked, it is neutral like any plain row. With a tier it takes
 * the colour of what pays out, and with every tier reached the disc is filled.
 */
export function badgeColours(
  tier: number,
  tiers: number
): { reached: BadgeColour; track: BadgeColour; disc: BadgeColour; glyph: BadgeColour } {
  if (tier <= 0) {
    return { reached: 'border', track: 'border', disc: 'secondary', glyph: 'muted' };
  }
  if (tier >= tiers) {
    return { reached: 'xp', track: 'xp', disc: 'xp', glyph: 'xpForeground' };
  }
  return { reached: 'xp', track: 'border', disc: 'xpSoft', glyph: 'xp' };
}
