import type { Href } from 'expo-router';
import { View } from 'react-native';

import { formatXpAmount } from '@/lib/format';
import { AppIcon, iconFor, IconTile, type IconName } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonSpinner, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ListRow } from '@/ui/list-row';
import { ProgressBar } from '@/ui/progress-bar';
import { ProgressRing } from '@/ui/progress-ring';
import { Text } from '@/ui/text';

import { XpChip } from './chips';
import { Halo, RewardEarned, useEarnedMoment } from './reward';

/**
 * Where a quest stands. Never two at once:
 * - `open`: still being worked on.
 * - `claimable`: done, its reward is waiting.
 * - `claimed`: the reward was paid.
 */
export type QuestState = 'open' | 'claimable' | 'claimed';

type QuestProps = {
  /** The icon of what the quest counts: `countWorkouts`, `countSets`, `countVolume`. */
  icon: IconName;
  title: string;
  /** From 0 to 1. */
  progress: number;
  /** The same progress in numbers, with its unit: `2,250 / 5,000 kg`. */
  progressLabel: string;
  xp: number;
  state: QuestState;
};

type QuestCardProps = QuestProps & {
  /**
   * Gives a claimable card a breathing halo. Every claimable card is tinted and edged in `xp`, but
   * at most one per screen glows: with several quests ready the first, and none while a claim is
   * being celebrated.
   */
  glow?: boolean;
  /** The claim was sent and has not come back yet. */
  claiming?: boolean;
  onClaim?: () => void;
};

/**
 * One quest: what to do, the reward, progress, and the claim. The cadence is not on the card; the
 * section title carries it (`Today's quests`, `Weekly quests`, `Journey`).
 *
 * When `state` turns to `claimed` while the card is on screen, it plays the earned moment by
 * itself, then settles into the one-line claimed card.
 */
function QuestCard({
  icon,
  title,
  progress,
  progressLabel,
  xp,
  state,
  glow = false,
  claiming = false,
  onClaim,
}: QuestCardProps) {
  const celebrating = useEarnedMoment(state === 'claimed');

  if (celebrating) {
    return (
      <RewardEarned label="Quest complete" xp={xp}>
        <Text variant="muted">{title}</Text>
      </RewardEarned>
    );
  }

  if (state === 'claimed') {
    return (
      <Card>
        <View className="flex-row items-center gap-3">
          <IconTile name="done" tone="success" />
          <QuestText title={title} progressLabel={progressLabel} />
          <View className="flex-row items-center gap-1">
            <AppIcon name="done" size="sm" className="text-success" />
            <Text variant="muted" className="font-semibold text-success">
              Claimed
            </Text>
          </View>
        </View>
      </Card>
    );
  }

  const claimable = state === 'claimable';
  const ready = claimable && glow;
  return (
    <View className="relative">
      {ready && <Halo level="ready" breathing />}
      <Card className={claimable ? 'border-2 border-xp bg-xp-soft' : undefined}>
        <View className="flex-row items-center gap-3">
          <ProgressRing icon={claimable ? 'reward' : icon} value={progress} label={title} />
          <QuestText title={title} progressLabel={progressLabel} />
          <XpChip xp={xp} />
        </View>
        {!claimable && <ProgressBar value={progress} tone="xp" label={title} />}
        {claimable && (
          // The button does not glow. On a ready card the card carries the halo.
          <Button variant="reward" isDisabled={claiming} onPress={onClaim} aria-label="Claim reward">
            {claiming ? (
              <ButtonSpinner />
            ) : (
              <>
                <ButtonIcon as={iconFor('xp')} />
                <ButtonText>Claim reward</ButtonText>
              </>
            )}
          </Button>
        )}
      </Card>
    </View>
  );
}

function QuestText({ title, progressLabel }: { title: string; progressLabel: string }) {
  return (
    <View className="min-w-0 flex-1 gap-0.5">
      <Text variant="strong">{title}</Text>
      <Text variant="muted" className="tabular-nums">
        {progressLabel}
      </Text>
    </View>
  );
}

type QuestRowProps = QuestProps & {
  /** Where the row leads: the screen with the full quest card. */
  href?: Href;
};

/**
 * The same quest as one line of a list card, for today's quests on the Train screen. It leads with
 * a ring that fills up, which no other list has. A claimable quest is tinted and ends in a filled
 * `Claim`; claiming happens on the quest's own card, which the row leads to.
 */
function QuestRow({ icon, title, progress, progressLabel, xp, state, href }: QuestRowProps) {
  const claimed = state === 'claimed';
  const claimable = state === 'claimable';
  return (
    <View className={claimable ? 'bg-xp-soft' : undefined}>
      <ListRow
        href={href}
        leading={
          <ProgressRing
            icon={claimed ? 'done' : claimable ? 'reward' : icon}
            value={claimed ? 1 : progress}
            tone={claimed ? 'success' : 'xp'}
            label={title}
          />
        }
        title={title}
        quiet={claimed}
        trailing={
          claimable ? (
            <View className="h-9 flex-row items-center gap-1 rounded-full bg-xp px-3">
              <AppIcon name="xp" size="sm" className="text-xp-foreground" />
              <Text variant="strong" className="font-extrabold text-xp-foreground">
                Claim
              </Text>
            </View>
          ) : (
            <XpChip xp={xp} claimed={claimed} />
          )
        }>
        {claimable ? (
          <Text variant="muted" className="font-bold text-xp">
            Done. {formatXpAmount(xp)} is yours
          </Text>
        ) : (
          <Text variant="muted" className="tabular-nums">
            {claimed ? 'Claimed' : progressLabel}
          </Text>
        )}
      </ListRow>
    </View>
  );
}

export { QuestCard, QuestRow };
