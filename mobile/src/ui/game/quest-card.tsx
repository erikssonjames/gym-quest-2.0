import type { Href } from 'expo-router';
import { View } from 'react-native';

import { AppIcon, iconFor, IconTile, type IconName } from '@/ui/app-icon';
import { Button, ButtonIcon, ButtonSpinner, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { ListRow } from '@/ui/list-row';
import { ProgressBar } from '@/ui/progress-bar';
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
   * Gives a claimable card the ready treatment: tinted, edged in `xp`, with a breathing halo. At
   * most one card per screen: with several quests ready, glow the first, and none while a claim
   * is being celebrated.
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
      <Card className={ready ? 'border-xp bg-xp-soft' : undefined}>
        <View className="flex-row items-center gap-3">
          <IconTile name={icon} tone={claimable ? 'xp' : 'neutral'} />
          <QuestText title={title} progressLabel={progressLabel} />
          <XpChip xp={xp} />
        </View>
        <ProgressBar value={progress} tone={claimable ? 'xp' : 'primary'} label={title} />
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
 * The same quest as one line of a list card, for today's quests on the Train screen. A claimable
 * quest reads `Ready`; claiming happens on the quest's own card.
 */
function QuestRow({ icon, title, progress, progressLabel, xp, state, href }: QuestRowProps) {
  const claimed = state === 'claimed';
  const claimable = state === 'claimable';
  return (
    <ListRow
      href={href}
      leading={
        <IconTile
          name={claimed ? 'done' : icon}
          tone={claimed ? 'success' : claimable ? 'xp' : 'neutral'}
        />
      }
      title={title}
      trailing={<XpChip xp={xp} claimed={claimed} />}>
      <View className="flex-row items-center gap-2">
        <ProgressBar
          value={progress}
          tone={claimed ? 'success' : claimable ? 'xp' : 'primary'}
          size="sm"
          label={title}
          className="flex-1"
        />
        {claimable ? (
          <Text variant="muted" className="font-bold text-xp">
            Ready
          </Text>
        ) : (
          <Text variant="muted" className="tabular-nums">
            {claimed ? 'Claimed' : progressLabel}
          </Text>
        )}
      </View>
    </ListRow>
  );
}

export { QuestCard, QuestRow };
