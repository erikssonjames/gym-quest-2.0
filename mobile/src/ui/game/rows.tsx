import type { Href } from 'expo-router';
import { View } from 'react-native';

import {
  calendarDay,
  formatCount,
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

import { BadgeEmblem } from './badge-emblem';
import { HeldChip, TierChip } from './chips';

/** The day something was on, as a leaf of a calendar: the month over the day. */
function DateTile({ date }: { date: Date | string }) {
  const { month, day, spoken } = calendarDay(date);
  return (
    <View
      accessible
      accessibilityLabel={spoken}
      className="h-11 w-11 overflow-hidden rounded-md border border-border bg-card">
      <View className="h-4 items-center justify-center bg-secondary">
        <Text variant="label" className="text-[9px] leading-[12px]">
          {month}
        </Text>
      </View>
      <View className="flex-1 items-center justify-center">
        <Text variant="strong" className="text-[16px] leading-5 font-extrabold tabular-nums">
          {day}
        </Text>
      </View>
    </View>
  );
}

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
 * does not get its own. A session leads with its day, as in a diary, so a list of them is told from
 * any other list at a glance. The XP is the only coloured thing in the row, so it never reads as metadata.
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
      leading={<DateTile date={endedAt} />}
      title={name ?? 'Freestyle session'}
      subtitle={joinMeta(
        // The tile says which day it was; these two are quicker to read as words.
        ['Today', 'Yesterday'].find((word) => word === formatDay(endedAt)),
        formatCount(sets, 'set'),
        // Holds and bodyweight sets lift nothing that is counted.
        volumeKg > 0 && formatKg(volumeKg)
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
  /** The icon of what the badge counts: `countWorkouts`, `countStreak`, `skillPush`. */
  icon: IconName;
  name: string;
  /** The tier reached. 0 while the badge is locked. */
  tier: number;
  /** How many tiers the badge has. */
  tiers: number;
  /** How far the next tier is, from 0 to 1. */
  progress: number;
  /** The same in numbers, with the unit: `5,280 / 10,000 kg`. Left out once every tier is unlocked. */
  progressLabel?: string;
};

/**
 * One badge as a line in the badges list: its name, the tier reached, and progress to the next.
 * Badges pay XP by themselves, so there is no button and no claimed state. Tiers use one colour,
 * because a badge can have any number of them: the ring of its emblem has an arc for each.
 */
function BadgeRow({ icon, name, tier, tiers, progress, progressLabel }: BadgeRowProps) {
  const maxed = progressLabel === undefined;
  return (
    <ListRow
      leading={<BadgeEmblem icon={icon} tier={tier} tiers={tiers} />}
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

type RecordRowProps = {
  /** The icon of what the row is about: `personalRecord`, or the icon of the exercise's kind. */
  icon: IconName;
  /** The exercise, or what the record is of: `Bench Press`, `Heaviest set`. */
  title: string;
  /** One line of detail: `Heaviest set · was 60 kg`, `65 kg × 5 · 24 Nov`. */
  detail?: string;
  /** The record itself, written out: `65 kg`, `12 reps`, `1 min 35 s`. */
  amount: string;
  /** It was just set: the tile takes the colour of a record. */
  fresh?: boolean;
  /** Makes the row open another screen. The amount stays at the right end. */
  href?: Href;
};

/**
 * One personal record as a line in a list card. The amount is the bold thing in the row, but a
 * record pays no XP, so it is never `xp`-coloured: only the tile of a record that was just set is.
 */
function RecordRow({ icon, title, detail, amount, fresh = false, href }: RecordRowProps) {
  return (
    <ListRow
      href={href}
      leading={<IconTile name={icon} tone={fresh ? 'record' : 'neutral'} />}
      title={title}
      subtitle={detail}
      trailing={
        <Text variant="strong" className="font-bold tabular-nums">
          {amount}
        </Text>
      }
    />
  );
}

type LeaderboardRowProps = {
  /** 1 for the first place. */
  rank: number;
  /** The name the player goes by. */
  name: string;
  /** One line of detail: `150 kg × 1 · 24 Nov`. */
  detail?: string;
  /** What the board ranks by, written out: `150 kg`. */
  amount: string;
  /** It is the reader's own place. */
  me?: boolean;
  /** Who it is, as a picture: their avatar at 36px. */
  face?: React.ReactNode;
  /** Makes the row open another screen: the video the place rests on. The amount stays at the right end. */
  href?: Href;
};

/** The places that stand out on a board. */
const PODIUM = 3;

/**
 * One place on a leaderboard as a line in a list card. The place stands where a row's icon would,
 * the first three in the colour of a record, with the player's face after it.
 * The reader's own place is the one row with colour: `primary`, as the player's own things are.
 */
function LeaderboardRow({ rank, name, detail, amount, me = false, face, href }: LeaderboardRowProps) {
  return (
    <ListRow
      href={href}
      leading={
        <View className="flex-row items-center gap-2">
          <View
            accessible
            accessibilityLabel={`Place ${formatNumber(rank)}`}
            className={`h-9 min-w-9 items-center justify-center rounded-md px-1 ${me ? 'bg-primary-soft' : rank <= PODIUM ? 'bg-record-soft' : 'bg-secondary'}`}>
            <Text
              variant="strong"
              className={`font-extrabold tabular-nums ${me ? 'text-primary' : rank <= PODIUM ? 'text-record' : 'text-muted-foreground'}`}>
              {formatNumber(rank)}
            </Text>
          </View>
          {face}
        </View>
      }
      title={me ? `${name} (you)` : name}
      subtitle={detail}
      trailing={
        <Text variant="strong" className="font-bold tabular-nums">
          {amount}
        </Text>
      }
    />
  );
}

export { BadgeRow, DateTile, HeldXpRow, LeaderboardRow, RecordRow, SessionRow, SkillRow, XpRow };
