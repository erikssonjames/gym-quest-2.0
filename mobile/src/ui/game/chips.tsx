import { View } from 'react-native';

import { formatNumber, formatXpAmount } from '@/lib/format';
import { AppIcon, iconFor } from '@/ui/app-icon';
import { Badge, BadgeIcon, BadgeText } from '@/ui/badge';
import { Text } from '@/ui/text';

/**
 * Small pills that carry one fact. A chip sits at the right end of a row or header, one per row.
 * An XP amount that was already paid is not a chip: it is a bold `xp` figure, as in a session row.
 */

type XpChipProps = {
  xp: number;
  /** The reward was claimed: the chip stays, dimmed. */
  claimed?: boolean;
};

/** A reward on offer. */
function XpChip({ xp, claimed = false }: XpChipProps) {
  return (
    <Badge variant="xp" className={claimed ? 'opacity-55' : undefined}>
      <BadgeIcon as={iconFor('xp')} />
      <BadgeText>{formatXpAmount(xp)}</BadgeText>
    </Badge>
  );
}

/**
 * XP the plausibility check is holding back. Neutral on purpose: held XP is not an error, so it is
 * never `danger`, and it never glows.
 */
function HeldChip() {
  return (
    <View className="h-[26px] flex-row items-center rounded-full border border-dashed border-muted-foreground px-2">
      <Text variant="muted" className="font-bold">
        XP held
      </Text>
    </View>
  );
}

/** The tier reached in a badge, or `Locked` before the first one. */
function TierChip({ tier }: { tier: number }) {
  return (
    <Badge variant={tier > 0 ? 'xp' : 'neutral'}>
      <BadgeText>{tier > 0 ? `Tier ${formatNumber(tier)}` : 'Locked'}</BadgeText>
    </Badge>
  );
}

/**
 * The current streak in weeks, in a screen header. With no streak it turns neutral and shows 0.
 * The streak counts weeks, not days: training needs rest days, and a streak of days would punish
 * taking them.
 */
function StreakChip({ weeks }: { weeks: number }) {
  const active = weeks > 0;
  const colour = active ? 'text-primary' : 'text-muted-foreground';
  return (
    <View
      accessible
      accessibilityLabel={`${formatNumber(weeks)} week streak`}
      className={`h-9 flex-row items-center gap-1 rounded-full px-3 ${active ? 'bg-primary-soft' : 'bg-secondary'}`}>
      <AppIcon name="streak" className={`h-[18px] w-[18px] ${colour}`} />
      <Text variant="strong" className={`font-extrabold tabular-nums ${colour}`}>
        {formatNumber(weeks)}
      </Text>
    </View>
  );
}

export { HeldChip, StreakChip, TierChip, XpChip };
