import { useEffect } from 'react';
import { Modal, View } from 'react-native';

import { formatNumber, formatXp, joinMeta } from '@/lib/format';
import { successHaptic } from '@/lib/haptics';
import { Button, ButtonText } from '@/ui/button';
import { Text } from '@/ui/text';

import { RankEmblem } from './rank-emblem';
import { Halo, Sparkles, type Spark } from './reward';

const DISC = 144;

/** Around the disc, as the design system places them. */
const SPARKS: Spark[] = [
  { left: -18, top: 18 },
  { left: 12, top: -14, small: true, delay: 150 },
  { left: 142, top: 34, delay: 300 },
  { left: 128, top: 132, small: true, delay: 450 },
  { left: -10, top: 116, small: true, delay: 600 },
];

type LevelUpProps = {
  portrait?: React.ReactNode;
  /** The level reached. If one payout crossed several, the last of them. */
  level: number;
  totalXp: number;
  /** The rank this level is the first of, when it is one: its emblem takes the place of the disc. */
  rank?: { id: string; name: string };
  onDismiss: () => void;
};

/**
 * The moment a payout takes the player to a new level. It is the only reward moment that takes the
 * whole screen, and it stays until dismissed. Show it after the earned moment that caused it, not
 * instead of it. A level that reaches a new rank is told as the rank: its emblem, its name, and
 * the level in the line under it.
 */
function LevelUp({ portrait, level, totalXp, rank, onDismiss }: LevelUpProps) {
  useEffect(() => {
    successHaptic();
  }, []);

  return (
    <View className="flex-1 items-center justify-center gap-2 bg-background p-6">
      <View className="relative mb-4" style={{ width: DISC, height: DISC }}>
        <Halo level="earned" radius={DISC / 2} />
        {rank ? (
          <RankEmblem rank={rank.id} size={DISC} />
        ) : (
          <View className="h-full w-full items-center justify-center rounded-full border border-xp bg-xp-soft">
            <Text variant="label">Level</Text>
            <Text variant="title" className="text-xp tabular-nums">
              {formatNumber(level)}
            </Text>
          </View>
        )}
        <Sparkles sparks={SPARKS} stay />
      </View>
      {portrait}
      <Text variant="heading" role="heading" aria-level={1}>
        {rank ? `${rank.name} reached` : `Level ${formatNumber(level)} reached`}
      </Text>
      <Text variant="muted">
        {joinMeta(rank && `Level ${formatNumber(level)}`, `${formatXp(totalXp)} total`)}
      </Text>
      {/* The button does not glow. */}
      <Button className="mt-4 w-full max-w-[326px]" onPress={onDismiss}>
        <ButtonText>Keep going</ButtonText>
      </Button>
    </View>
  );
}

/** `LevelUp` over whatever screen the player is on. Rendered only while `visible`. */
function LevelUpModal({ visible, ...props }: LevelUpProps & { visible: boolean }) {
  return (
    <Modal visible={visible} animationType="fade" onRequestClose={props.onDismiss}>
      {visible && <LevelUp {...props} />}
    </Modal>
  );
}

export { LevelUp, LevelUpModal };
