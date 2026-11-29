import { createElement, useMemo } from 'react';
import { View } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { iconFor, type IconName } from '@/ui/app-icon';
import { BADGE_RING, badgeColours, type BadgeColour } from '@/ui/art/badges';
import { ART_BOX, ringArcs } from '@/ui/art/shapes';

type BadgeEmblemProps = {
  /** The icon of what the badge counts. */
  icon: IconName;
  /** The tier reached. 0 while the badge is locked. */
  tier: number;
  /** How many tiers the badge has: the ring has an arc for each. */
  tiers: number;
  /** How wide and tall it is drawn. 44 in the badges list. */
  size?: number;
};

// The emblem's colours are the design system's: the token behind each role.
const TOKENS: Record<BadgeColour, string> = {
  xp: '--color-xp',
  xpSoft: '--color-xp-soft',
  xpForeground: '--color-xp-foreground',
  secondary: '--color-secondary',
  border: '--color-border',
  muted: '--color-muted-foreground',
};
const ROLES = Object.keys(TOKENS) as BadgeColour[];

/**
 * The emblem of a badge: the icon of what it counts on a disc, inside a ring with one arc per
 * tier. The arcs of the tiers reached are filled. A locked badge is neutral, one with a tier takes
 * the colour of what pays out, and one with every tier reached is filled. It is decoration: the
 * row says the name and the tier in words.
 */
function BadgeEmblem({ icon, tier, tiers, size = 44 }: BadgeEmblemProps) {
  const values = useCSSVariable(ROLES.map((role) => TOKENS[role]));
  const colour = (role: BadgeColour) => {
    const value = values[ROLES.indexOf(role)];
    return typeof value === 'string' ? value : undefined;
  };
  const parts = Math.max(1, tiers);
  const arcs = useMemo(
    () => ringArcs(ART_BOX / 2, ART_BOX / 2, BADGE_RING.radius, parts, BADGE_RING.gap),
    [parts]
  );
  const colours = badgeColours(tier, parts);

  return (
    <View
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      aria-hidden
      style={{ width: size, height: size }}>
      <Svg width={size} height={size} viewBox={`0 0 ${ART_BOX} ${ART_BOX}`}>
        {arcs.map((d, index) => (
          <Path
            key={index}
            d={d}
            fill="none"
            stroke={colour(index < tier ? colours.reached : colours.track)}
            strokeWidth={BADGE_RING.width}
            strokeLinecap="round"
          />
        ))}
        <Circle cx={ART_BOX / 2} cy={ART_BOX / 2} r={BADGE_RING.disc} fill={colour(colours.disc)} />
      </Svg>
      <View className="absolute inset-0 items-center justify-center">
        {createElement(iconFor(icon), {
          size: Math.round((size * BADGE_RING.glyph) / ART_BOX),
          color: colour(colours.glyph),
        })}
      </View>
    </View>
  );
}

export { BadgeEmblem };
