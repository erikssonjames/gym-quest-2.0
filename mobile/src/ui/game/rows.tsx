import type { Href } from 'expo-router';
import { View } from 'react-native';

import { formatDay, formatKg, formatNumber, formatXpAmount, joinMeta } from '@/lib/format';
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

export { BadgeRow, SessionRow };
