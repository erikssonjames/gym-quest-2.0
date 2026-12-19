import { Fragment } from 'react';
import { View } from 'react-native';

import { formatCount, formatNumber } from '@/lib/format';
import { AppIcon, type IconName } from '@/ui/app-icon';
import { rankCard } from '@/ui/art/rank-cards';
import { Divider } from '@/ui/divider';
import { Text } from '@/ui/text';

import { XpChip } from './chips';
import { PlainGradient, RankSurface } from './level-card';
import { RankEmblem } from './rank-emblem';

/**
 * What a post is about, one component per kind. Each has a shape and a colour of its own, so that
 * a feed can be read by looking: a session is figures over a list, a level is the card of its
 * rank, a reward is purple, and a record and a place on a leaderboard are gold.
 */

/** One figure of a session, over its unit. */
function Figure({ icon, value, unit }: { icon: IconName; value: string; unit: string }) {
  return (
    <View className="min-w-0 flex-1 items-center gap-0.5 rounded-md bg-primary-soft px-1 py-2.5">
      <AppIcon name={icon} size="sm" className="text-primary" />
      <Text variant="stat" numberOfLines={1}>
        {value}
      </Text>
      <Text variant="label" className="text-[10px]">
        {unit}
      </Text>
    </View>
  );
}

/** As many dots as fit next to the name of an exercise. */
const MOST_DOTS = 8;

type WorkoutPostProps = {
  title: string;
  minutes: number;
  sets: number;
  /** Left out when nothing was lifted. */
  volumeKg?: number;
  exercises: { name: string; sets: number }[];
  /** How many exercises there were besides these. */
  moreExercises: number;
  /** As many exercises as are listed. The rest is counted. */
  limit?: number;
};

/** A shared session: how long, how much, and a line per exercise with a dot for every set of it. */
function WorkoutPost({
  title,
  minutes,
  sets,
  volumeKg,
  exercises,
  moreExercises,
  limit = exercises.length,
}: WorkoutPostProps) {
  const listed = exercises.slice(0, limit);
  const more = exercises.length - listed.length + moreExercises;
  return (
    <View className="gap-3">
      <Text variant="heading">{title}</Text>
      <View className="flex-row gap-2">
        <Figure icon="exerciseHold" value={formatNumber(minutes)} unit="Minutes" />
        <Figure icon="countSets" value={formatNumber(sets)} unit={sets === 1 ? 'Set' : 'Sets'} />
        {volumeKg !== undefined && (
          <Figure icon="countVolume" value={formatNumber(volumeKg)} unit="Kg lifted" />
        )}
      </View>
      <View className="gap-2">
        {listed.map((exercise, index) => (
          <View key={index} className="flex-row items-center gap-3">
            <Text variant="strong" className="min-w-0 flex-1" numberOfLines={1}>
              {exercise.name}
            </Text>
            <View
              accessibilityElementsHidden
              importantForAccessibility="no-hide-descendants"
              className="flex-row gap-1">
              {Array.from({ length: Math.min(exercise.sets, MOST_DOTS) }, (_, dot) => (
                <View key={dot} className="h-2 w-2 rounded-full bg-primary" />
              ))}
            </View>
            <Text variant="muted" className="w-12 text-right tabular-nums">
              {formatCount(exercise.sets, 'set')}
            </Text>
          </View>
        ))}
        {more > 0 && (
          <Text variant="muted">and {formatCount(more, 'more exercise', 'more exercises')}</Text>
        )}
      </View>
    </View>
  );
}

type LevelPostProps = {
  title: string;
  lines: string[];
  /** The `id` of the rank the player was in then. */
  rank: string;
  level: number;
};

/** A level that was reached, on the card of the rank the player was in then. */
function LevelPost({ title, lines, rank, level }: LevelPostProps) {
  const look = rankCard(rank, level);
  return (
    <View
      className={`flex-row items-center gap-4 overflow-hidden rounded-lg px-4 py-4 ${look ? '' : 'border border-xp'}`}>
      {look ? <RankSurface look={look} /> : <PlainGradient />}
      <RankEmblem rank={rank} size={64} />
      <View className="min-w-0 flex-1 gap-0.5">
        <Text variant="heading" style={look && { color: look.text }}>
          {title}
        </Text>
        {lines.map((line) => (
          <Text key={line} variant="muted" style={look && { color: look.quiet }}>
            {line}
          </Text>
        ))}
      </View>
    </View>
  );
}

/** A reward that was earned: a badge's tier, a quest. */
function RewardPost({ title, lines, xp }: { title: string; lines: string[]; xp?: number }) {
  return (
    <View className="flex-row items-center gap-3 rounded-lg bg-xp-soft px-4 py-4">
      <View className="h-12 w-12 items-center justify-center rounded-full bg-xp">
        <AppIcon name="rank" className="h-6 w-6 text-xp-foreground" />
      </View>
      <View className="min-w-0 flex-1 gap-0.5">
        <Text variant="strong">{title}</Text>
        {lines.map((line) => (
          <Text key={line} variant="muted">
            {line}
          </Text>
        ))}
      </View>
      {xp !== undefined && <XpChip xp={xp} />}
    </View>
  );
}

type RecordPostProps = {
  /** `personalRecord`, or `leaderboard` for a place on one. */
  icon: IconName;
  title: string;
  records: {
    title: string;
    /** What was done: `70 kg for 8 reps`. */
    amount?: string;
    /** What it beat: `up from 60 kg`. */
    before?: string;
  }[];
  children?: React.ReactNode;
};

/** Records that were set, or a place on a leaderboard: a gold head over a line for each. */
function RecordPost({ icon, title, records, children }: RecordPostProps) {
  return (
    <View className="overflow-hidden rounded-lg border border-record bg-record-soft">
      <View className="flex-row items-center gap-3 px-4 py-3">
        <AppIcon name={icon} className="h-6 w-6 text-record" />
        <Text variant="strong" className="min-w-0 flex-1">
          {title}
        </Text>
      </View>
      {records.map((record, index) => (
        <Fragment key={index}>
          <Divider />
          <View className="flex-row items-center gap-3 bg-card px-4 py-2.5">
            <View className="min-w-0 flex-1">
              <Text variant={record.amount ? 'strong' : 'muted'}>{record.title}</Text>
              {record.before && <Text variant="muted">{record.before}</Text>}
            </View>
            {record.amount && (
              <Text variant="strong" className="max-w-[55%] text-right font-extrabold text-record tabular-nums">
                {record.amount}
              </Text>
            )}
          </View>
        </Fragment>
      ))}
      {children}
    </View>
  );
}

export { LevelPost, RecordPost, RewardPost, WorkoutPost };
