import type { Href } from 'expo-router';
import { View } from 'react-native';

import {
  formatDay,
  formatKg,
  formatNumber,
  formatXp,
  formatXpAmount,
  joinMeta,
} from '@/lib/format';
import { iconFor, IconTile, type IconName } from '@/ui/app-icon';
import { Badge, BadgeIcon, BadgeText } from '@/ui/badge';
import { ListRow } from '@/ui/list-row';
import { ProgressBar } from '@/ui/progress-bar';
import { Text } from '@/ui/text';

import { HeldChip, TierChip } from './chips';

type SessionRowProps = {
  /** The plan the session followed. A session without one is a freestyle session. */
  name?: string;
  /** When it ended: a `Date` or an ISO timestamp. */
  endedAt: Date | string;
  sets: number;
  volumeKg: number;
  /** What the session paid. Left out while nothing has been paid for it. */
  xp?: number;
  /** The plausibility check is holding the XP back. */
  held?: boolean;
  /** The session is saved on this phone and has not reached the backend yet. */
  waiting?: boolean;
  /** Makes the row open the session. */
  href?: Href;
};

/**
 * One finished workout as a line in a list of sessions. Sessions share one list card; a session
 * does not get its own. The XP is the only coloured thing in the row, so it never reads as metadata.
 * The right end holds one thing: `Not synced`, the held chip or the XP, in that order of urgency.
 */
function SessionRow({
  name,
  endedAt,
  sets,
  volumeKg,
  xp,
  held = false,
  waiting = false,
  href,
}: SessionRowProps) {
  return (
    <ListRow
      href={href}
      leading={<IconTile name="session" />}
      title={name ?? 'Freestyle session'}
      subtitle={joinMeta(
        formatDay(endedAt),
        `${formatNumber(sets)} ${sets === 1 ? 'set' : 'sets'}`,
        formatKg(volumeKg)
      )}
      trailing={
        waiting ? (
          <Badge variant="neutral">
            <BadgeIcon as={iconFor('notSynced')} />
            <BadgeText>Not synced</BadgeText>
          </Badge>
        ) : held ? (
          <HeldChip />
        ) : xp !== undefined ? (
          <Text variant="strong" className="font-bold text-xp tabular-nums">
            {formatXpAmount(xp)}
          </Text>
        ) : undefined
      }
    />
  );
}

type BadgeRowProps = {
  /** The icon of what the badge counts: `countVolume`, `countWorkouts`, `countStreak`. */
  icon: IconName;
  name: string;
  /** The tier reached. 0 while the badge is locked. */
  tier: number;
  /** How far the next tier is, from 0 to 1. */
  progress: number;
  /** The same in numbers, with the unit: `5,280 / 10,000 kg`. Left out once every tier is unlocked. */
  progressLabel?: string;
};

/**
 * One badge as a line in the badges list: its name, the tier reached, and progress to the next.
 * Badges pay XP by themselves, so there is no button and no claimed state. Tiers use one colour,
 * because a badge can have any number of them.
 */
function BadgeRow({ icon, name, tier, progress, progressLabel }: BadgeRowProps) {
  const maxed = progressLabel === undefined;
  return (
    <ListRow
      leading={<IconTile name={icon} tone={tier > 0 ? 'xp' : 'neutral'} size="md" round />}
      title={name}
      trailing={<TierChip tier={tier} />}>
      <View className="gap-1">
        <ProgressBar value={maxed ? 1 : progress} tone="xp" size="sm" label={name} />
        <Text variant="muted" className="tabular-nums">
          {maxed ? 'Maxed out' : progressLabel}
        </Text>
      </View>
    </ListRow>
  );
}

type SkillRowProps = {
  /** The icon of the skill: `skillPush`, `skillLegs`. */
  icon: IconName;
  name: string;
  level: number;
  /** XP earned in the skill since reaching `level`. */
  xpIntoLevel: number;
  /** XP between `level` and the next one. */
  xpForLevel: number;
};

/**
 * One skill as a line in the skills list: its name, its level, and how far the next one is. Like
 * the level card it says what is left, not what is done. Skills share one list card.
 */
function SkillRow({ icon, name, level, xpIntoLevel, xpForLevel }: SkillRowProps) {
  const remaining = Math.max(0, xpForLevel - xpIntoLevel);
  return (
    <ListRow
      leading={<IconTile name={icon} tone="xp" size="md" round />}
      title={name}
      trailing={
        <Badge variant="xp">
          <BadgeText>Level {formatNumber(level)}</BadgeText>
        </Badge>
      }>
      <View className="gap-1">
        <ProgressBar
          value={xpForLevel > 0 ? xpIntoLevel / xpForLevel : 0}
          tone="xp"
          size="sm"
          label={`${name}: progress to level ${formatNumber(level + 1)}`}
        />
        <Text variant="muted" className="tabular-nums">
          {formatXp(remaining)} to level {formatNumber(level + 1)}
        </Text>
      </View>
    </ListRow>
  );
}

type XpRowProps = {
  /** What paid: `XP earned`. */
  title: string;
  /** One line of detail, such as the split over skills: `Push 300 · Pull 150`. */
  detail?: string;
  xp: number;
};

/**
 * XP that was paid, as a line in a list card: what it was for, and the amount as the bold `xp`
 * figure a paid amount always is. The resting state of a payout once its earned moment is over.
 */
function XpRow({ title, detail, xp }: XpRowProps) {
  return (
    <ListRow
      leading={<IconTile name="xp" tone="xp" />}
      title={title}
      subtitle={detail}
      trailing={
        <Text variant="strong" className="font-bold text-xp tabular-nums">
          {formatXpAmount(xp)}
        </Text>
      }
    />
  );
}

type HeldXpRowProps = {
  /** One line of detail, such as the split over skills: `Push 300 · Pull 150`. */
  detail?: string;
  /** What is set aside. */
  xp: number;
};

/**
 * XP that is held until someone has reviewed the session, as a line in a list card. It takes the
 * place of the `XpRow`. Neutral like the held chip: held XP is not an error and not a reward yet,
 * so the amount has no colour and no plus sign.
 */
function HeldXpRow({ detail, xp }: HeldXpRowProps) {
  return (
    <ListRow
      leading={<IconTile name="held" />}
      title="XP held"
      subtitle={detail}
      trailing={
        <Text variant="strong" className="font-bold text-muted-foreground tabular-nums">
          {formatXp(xp)}
        </Text>
      }
    />
  );
}

export { BadgeRow, HeldXpRow, SessionRow, SkillRow, XpRow };
