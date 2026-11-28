import { useId } from 'react';
import { View } from 'react-native';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

import { formatNumber, formatXp } from '@/lib/format';
import { Card } from '@/ui/card';
import { ProgressBar } from '@/ui/progress-bar';
import { Text } from '@/ui/text';

type LevelCardProps = {
  level: number;
  /** Everything the player has earned. */
  totalXp: number;
  /** XP earned since reaching `level`. */
  xpIntoLevel: number;
  /** XP between `level` and the next one. */
  xpForLevel: number;
  /** Sweeps a shine across the bar: a payout just moved it. */
  shine?: boolean;
};

/**
 * The hero of the Train and Progress screens: the player's level, how far it is to the next one,
 * and the XP bar. Place it first, directly under the `ScreenHeader`, one per screen. It is the one
 * card with a gradient. The streak is not in it: that lives in the header as a `StreakChip`.
 */
function LevelCard({ level, totalXp, xpIntoLevel, xpForLevel, shine = false }: LevelCardProps) {
  const remaining = Math.max(0, xpForLevel - xpIntoLevel);
  return (
    <Card className="overflow-hidden border-xp">
      <LevelGradient />
      <View className="flex-row items-center gap-3">
        <View
          accessibilityElementsHidden
          importantForAccessibility="no-hide-descendants"
          className="h-[60px] w-[60px] items-center justify-center rounded-full border-2 border-xp bg-xp-soft">
          <Text
            variant="label"
            className="text-[9px] leading-[10px] font-extrabold tracking-[1px] text-xp">
            LVL
          </Text>
          <Text variant="reward" className="leading-[26px]">
            {formatNumber(level)}
          </Text>
        </View>
        <View className="min-w-0 flex-1 gap-0.5">
          <Text variant="heading">Level {formatNumber(level)}</Text>
          {/* What is left, not what is done. */}
          <Text variant="muted">
            {formatXp(remaining)} to level {formatNumber(level + 1)}
          </Text>
        </View>
        <View className="items-end gap-0.5">
          <Text variant="heading" className="tabular-nums">
            {formatNumber(totalXp)}
          </Text>
          <Text variant="label">Total XP</Text>
        </View>
      </View>
      <View className="gap-1">
        <ProgressBar
          value={xpForLevel > 0 ? xpIntoLevel / xpForLevel : 0}
          tone="xp"
          size="lg"
          shine={shine}
          label={`Progress to level ${formatNumber(level + 1)}`}
        />
        <View className="flex-row justify-between gap-2">
          <Text variant="muted" className="tabular-nums">
            {formatNumber(xpIntoLevel)}
          </Text>
          <Text variant="muted" className="tabular-nums">
            {formatXp(xpForLevel)}
          </Text>
        </View>
      </View>
    </Card>
  );
}

/** `xpSoft` fading into `surface` from the top-left corner, behind the card's content. */
function LevelGradient() {
  const id = `level-${useId().replace(/[^a-zA-Z0-9]/g, '')}`;
  const [from, to] = useCSSVariable(['--color-xp-soft', '--color-card']);
  if (typeof from !== 'string' || typeof to !== 'string') {
    return null;
  }
  return (
    <View className="pointer-events-none absolute inset-0">
      <Svg width="100%" height="100%">
        <Defs>
          <LinearGradient id={id} x1="0" y1="0" x2="1" y2="1">
            <Stop offset="0" stopColor={from} />
            <Stop offset="0.72" stopColor={to} />
          </LinearGradient>
        </Defs>
        <Rect width="100%" height="100%" fill={`url(#${id})`} />
      </Svg>
    </View>
  );
}

export { LevelCard };
