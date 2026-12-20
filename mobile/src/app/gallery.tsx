import { useEffect, useState } from 'react';
import { View } from 'react-native';
import { Uniwind } from 'uniwind';

import { addDays } from '@/lib/days';
import { IconTile, type IconName } from '@/ui/app-icon';
import { AVATARS } from '@/ui/art/avatars';
import { RANK_IDS } from '@/ui/art/ranks';
import { Avatar } from '@/ui/avatar';
import { BodyMap } from '@/ui/body-map';
import { BrandMark } from '@/ui/brand-mark';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { BadgeEmblem } from '@/ui/game/badge-emblem';
import { HeldChip, StreakChip, TierChip, XpChip } from '@/ui/game/chips';
import { ClaimBanner } from '@/ui/game/claim-banner';
import { LevelCard } from '@/ui/game/level-card';
import { LevelUpModal } from '@/ui/game/level-up';
import { LevelPost, RecordPost, RewardPost, WorkoutPost } from '@/ui/game/post-body';
import { QuestCard, QuestRow, type QuestState } from '@/ui/game/quest-card';
import { RankEmblem } from '@/ui/game/rank-emblem';
import { EARNED_MOMENT_MS, RewardEarned } from '@/ui/game/reward';
import {
  BadgeRow,
  HeldXpRow,
  LeaderboardRow,
  RecordRow,
  SessionRow,
  SkillRow,
  XpRow,
} from '@/ui/game/rows';
import { LineChart } from '@/ui/line-chart';
import { ListRow, Stat } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { ProgressBar } from '@/ui/progress-bar';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';
import { TrainingCalendar } from '@/ui/training-calendar';
import { UnreadCount, UnreadDot } from '@/ui/unread';

/**
 * Every game component with made-up data, to look at in both themes. Development builds only: the
 * root layout does not let a release build open this route. Nothing here is real; a screen that
 * shows the player these components gets its data from the API.
 */
export default function GalleryScreen() {
  return (
    <Screen>
      <ScreenHeader
        title="Gallery"
        subtitle="Game components with made-up data."
        backTo="/"
        accessory={<StreakChip weeks={3} />}
      />
      <ThemeSwitch />

      <Section label="Level card by rank">
        {LEVEL_CARDS.map(([level, rank, nextRank]) => (
          <LevelCard
            key={level}
            level={level}
            rank={rank}
            nextRank={nextRank}
            totalXp={level * level * 120}
            xpIntoLevel={1936}
            xpForLevel={3500}
          />
        ))}
      </Section>

      <Section label="Avatars">
        <Card>
          <View className="flex-row flex-wrap gap-3">
            {AVATARS.map((avatar) => (
              <Avatar key={avatar.id} drawing={avatar} size={56} />
            ))}
          </View>
          <View className="flex-row flex-wrap items-center gap-4">
            <Avatar drawing={AVATARS[0]} size={72} rank="diamond" />
            <Avatar drawing={AVATARS[4]} size={44} rank="gold" />
            <Avatar drawing={AVATARS[7]} size={28} />
          </View>
        </Card>
      </Section>

      <Section label="Unread">
        <Card>
          <View className="flex-row items-center gap-3">
            <UnreadDot />
            <UnreadCount count={1} />
            <UnreadCount count={12} />
            <UnreadCount count={3} tone="xp" />
          </View>
        </Card>
      </Section>

      <ClaimBanner count={2} xp={450} href="/gallery" />

      <Section label="Posts">
        <Card>
          <WorkoutPost
            title="Finished Leg day"
            minutes={52}
            sets={19}
            volumeKg={10560}
            exercises={[
              { name: 'Back Squat', sets: 6 },
              { name: 'Romanian Deadlift', sets: 4 },
              { name: 'Leg Press', sets: 5 },
            ]}
            moreExercises={2}
          />
        </Card>
        <Card>
          <LevelPost title="Reached level 70" lines={['A new rank: Diamond']} rank="diamond" level={70} />
        </Card>
        <Card>
          <RewardPost title="Earned the badge Granite, tier 2" lines={[]} xp={400} />
        </Card>
        <Card>
          <RecordPost
            icon="personalRecord"
            title="Set 2 personal records"
            records={[
              { title: 'Bench Press', amount: '70 kg for 8 reps', before: 'up from 60 kg' },
              { title: 'Back Squat', amount: '100 kg for 5 reps', before: 'up from 95 kg' },
            ]}
          />
        </Card>
      </Section>

      <Section label="Ranks">
        <Card>
          <View className="flex-row flex-wrap gap-3">
            {RANK_IDS.map((rank) => (
              <View key={rank} className="items-center gap-1">
                <RankEmblem rank={rank} size={64} />
                <RankEmblem rank={rank} size={32} dull />
                <Text variant="muted">{rank}</Text>
              </View>
            ))}
          </View>
          <View className="flex-row flex-wrap items-center gap-2">
            {RANK_IDS.map((rank) => (
              <RankEmblem key={rank} rank={rank} />
            ))}
            <RankEmblem rank="a-rank-of-next-year" />
          </View>
        </Card>
      </Section>

      <Section label="Chips">
        <Card>
          <View className="flex-row flex-wrap items-center gap-3">
            <XpChip xp={300} />
            <XpChip xp={300} claimed />
            <HeldChip />
            <TierChip tier={2} />
            <TierChip tier={0} />
            <StreakChip weeks={3} />
            <StreakChip weeks={0} />
          </View>
        </Card>
      </Section>

      <Section label="Progress bar">
        <Card>
          <Text variant="muted">Anything else of the player</Text>
          <ProgressBar value={0.45} />
          <Text variant="muted">Quest claimed</Text>
          <ProgressBar value={1} tone="success" />
          <Text variant="muted">Level, badge or quest</Text>
          <ProgressBar value={0.28} tone="xp" />
        </Card>
      </Section>

      <QuestCards />

      <Section label="Today's quests">
        <Card size="flush">
          <QuestRow
            icon="countSets"
            title="Complete 8 sets today"
            progress={0.5}
            progressLabel="4 / 8"
            xp={400}
            state="open"
          />
          <Divider />
          <QuestRow
            icon="countWorkouts"
            title="Train today"
            progress={1}
            progressLabel="1 / 1"
            xp={50}
            state="claimable"
          />
          <Divider />
          <QuestRow
            icon="countVolume"
            title="Lift 1,000 kg today"
            progress={1}
            progressLabel="1,000 / 1,000 kg"
            xp={150}
            state="claimed"
          />
        </Card>
      </Section>

      <RewardMoments />

      <Section label="Recent sessions">
        <Card size="flush">
          <SessionRow name="Push day" endedAt={daysAgo(0)} sets={18} volumeKg={6240} xp={412} />
          <Divider />
          <SessionRow endedAt={daysAgo(1)} sets={6} volumeKg={2880} xp={590} />
          <Divider />
          <SessionRow endedAt={daysAgo(6)} sets={4} volumeKg={12400} xp={0} held />
          <Divider />
          <SessionRow name="Leg day" endedAt={daysAgo(0)} sets={12} volumeKg={5400} waiting />
          <Divider />
          <SessionRow name="Pull day" endedAt={daysAgo(2)} sets={15} volumeKg={4310} href="/gallery" />
        </Card>
      </Section>

      <Section label="Badges">
        <Card size="flush">
          <BadgeRow
            icon="countVolume"
            name="Weight Lifter"
            tier={2}
            tiers={5}
            progress={0.06}
            progressLabel="5,280 / 10,000 kg"
          />
          <Divider />
          <BadgeRow
            icon="countWorkouts"
            name="Frequent Lifter"
            tier={0}
            tiers={7}
            progress={0.6}
            progressLabel="3 / 5 workouts"
          />
          <Divider />
          <BadgeRow icon="countStreak" name="Consistent Lifter" tier={6} tiers={6} progress={1} />
        </Card>
        <Card>
          <View className="flex-row flex-wrap items-center gap-3">
            {BADGE_EMBLEMS.map(([icon, tier, tiers]) => (
              <BadgeEmblem key={icon} icon={icon} tier={tier} tiers={tiers} size={64} />
            ))}
          </View>
        </Card>
      </Section>

      <Section label="What a quest counts">
        <Card>
          <View className="flex-row flex-wrap gap-3">
            {QUEST_ICONS.map((icon) => (
              <IconTile key={icon} name={icon} />
            ))}
          </View>
        </Card>
      </Section>

      <Section label="Records">
        <Card size="flush">
          <RecordRow icon="personalRecord" title="Bench Press" detail="Heaviest set · +2.5 kg" amount="82.5 kg" fresh />
          <Divider />
          <RecordRow icon="exerciseWeights" title="Estimated one-rep max" detail="75 kg × 6 · 24 Nov" amount="90 kg" />
          <Divider />
          <RecordRow icon="exerciseHold" title="Longest hold" detail="Today" amount="1 min 35 s" href="/gallery" />
        </Card>
      </Section>

      <ChartOverTime />

      <DaysTrained />

      <MusclesTrained />

      <Section label="Leaderboard">
        <Card size="flush">
          <LeaderboardRow rank={1} name="iron_ida" detail="182.5 kg × 1 · 12 Nov" amount="182.5 kg" />
          <Divider />
          <LeaderboardRow rank={2} name="deadlift_dan" detail="180 kg × 2 · Yesterday" amount="180 kg" me />
          <Divider />
          <LeaderboardRow rank={128} name="quiet_quads" detail="60 kg × 1 · 3 Oct" amount="60 kg" />
        </Card>
      </Section>

      <Section label="Skills">
        <Card size="flush">
          <SkillRow icon="skillPush" name="Push" level={27} xpIntoLevel={310} xpForLevel={482} />
          <Divider />
          <SkillRow icon="skillPull" name="Pull" level={24} xpIntoLevel={12} xpForLevel={415} />
          <Divider />
          <SkillRow icon="skillLegs" name="Legs" level={1} xpIntoLevel={0} xpForLevel={123} />
          <Divider />
          <SkillRow icon="skillCore" name="Core" level={9} xpIntoLevel={140} xpForLevel={190} />
        </Card>
      </Section>

      <Section label="XP paid">
        <Card size="flush">
          <XpRow title="XP earned" detail="Push 1,200 · Core 450" xp={1650} />
        </Card>
      </Section>

      <Section label="XP held">
        <Card size="flush">
          <HeldXpRow detail="Push 300" xp={300} />
        </Card>
        <Card>
          <NoteList
            notes={[
              'The XP of this session is held until someone has reviewed it.',
              'Bench Press: 150 kg × 8 works out at 190 kg for one rep. The best of the earlier sessions works out at 76 kg.',
            ]}
          />
        </Card>
      </Section>

      <Section label="Stats and rows">
        <Card>
          <View className="flex-row gap-3">
            <Stat value="12" label="Workouts" />
            <Stat value="12.4k" label="Kg lifted" />
            <Stat value="3" label="Week streak" />
          </View>
        </Card>
        <Card size="flush">
          <ListRow
            href="/gallery"
            leading={<IconTile name="workouts" tone="primary" />}
            title="Push day"
            subtitle="6 exercises · 18 sets"
          />
        </Card>
      </Section>

      <Section label="Empty and failed">
        <Card size="flush">
          <EmptyState
            icon="session"
            title="No sessions yet"
            line="Workouts you finish show up here."
          />
        </Card>
        <Card size="flush" className="h-40">
          <ErrorState error={new Error('Could not reach HeroWeight.')} onRetry={() => undefined} />
        </Card>
      </Section>

      <Section label="Mark">
        <View className="flex-row items-end gap-3">
          <BrandMark size={96} />
          <BrandMark />
          <BrandMark size={40} />
        </View>
      </Section>
    </Screen>
  );
}

const RANK = {
  novice: { id: 'novice', name: 'Novice', level: 1 },
  bronze: { id: 'bronze', name: 'Bronze', level: 10 },
  iron: { id: 'iron', name: 'Iron', level: 20 },
  steel: { id: 'steel', name: 'Steel', level: 30 },
  silver: { id: 'silver', name: 'Silver', level: 40 },
  gold: { id: 'gold', name: 'Gold', level: 50 },
  platinum: { id: 'platinum', name: 'Platinum', level: 60 },
  diamond: { id: 'diamond', name: 'Diamond', level: 70 },
  master: { id: 'master', name: 'Master', level: 80 },
  champion: { id: 'champion', name: 'Champion', level: 90 },
  legend: { id: 'legend', name: 'Legend', level: 99 },
};
type Rank = (typeof RANK)[keyof typeof RANK];

/** A level in every rank, and one with every star beyond the last. */
const LEVEL_CARDS: [number, Rank, Rank?][] = [
  [4, RANK.novice, RANK.bronze],
  [13, RANK.bronze, RANK.iron],
  [22, RANK.iron, RANK.steel],
  [35, RANK.steel, RANK.silver],
  [47, RANK.silver, RANK.gold],
  [51, RANK.gold, RANK.platinum],
  [66, RANK.platinum, RANK.diamond],
  [74, RANK.diamond, RANK.master],
  [82, RANK.master, RANK.champion],
  [97, RANK.champion, RANK.legend],
  [99, RANK.legend],
  [104, RANK.legend],
  [131, RANK.legend],
  [160, RANK.legend],
  [180, RANK.legend],
  [200, RANK.legend],
];

/** A badge emblem per icon: locked, on the way through its tiers, and with every tier reached. */
const BADGE_EMBLEMS: [IconName, number, number][] = [
  ['countWorkouts', 0, 7],
  ['countSets', 2, 6],
  ['countReps', 1, 5],
  ['skillPush', 3, 4],
  ['skillPull', 4, 4],
  ['skillLegs', 1, 4],
  ['skillCore', 0, 4],
  ['countStreak', 6, 6],
];

const QUEST_ICONS: IconName[] = [
  'countWorkouts',
  'countSets',
  'countReps',
  'countHold',
  'countDays',
  'countSkills',
  'countStreak',
  'skillPush',
  'skillPull',
  'skillLegs',
  'skillCore',
];

/** Switches the whole app between the themes, whatever the device is set to. */
function ThemeSwitch() {
  return (
    <View className="flex-row gap-2">
      {(['light', 'dark', 'system'] as const).map((theme) => (
        <Button
          key={theme}
          variant="outline"
          size="sm"
          className="flex-1"
          onPress={() => Uniwind.setTheme(theme)}>
          <ButtonText>{theme.charAt(0).toUpperCase() + theme.slice(1)}</ButtonText>
        </Button>
      ))}
    </View>
  );
}

/** The four states of a quest card. Claiming the second plays the earned moment. */
function QuestCards() {
  const [state, setState] = useState<QuestState>('claimable');
  return (
    <Section label="Weekly quests">
      <QuestCard
        icon="countVolume"
        title="Lift 5,000 kg this week"
        progress={0.45}
        progressLabel="2,250 / 5,000 kg"
        xp={1000}
        state="open"
      />
      <QuestCard
        icon="countSets"
        title="Complete 8 sets today"
        progress={1}
        progressLabel="8 / 8"
        xp={400}
        state={state}
        glow
        onClaim={() => setState('claimed')}
      />
      <QuestCard
        icon="countWorkouts"
        title="Train today"
        progress={1}
        progressLabel="1 / 1"
        xp={50}
        state="claimed"
      />
      {state === 'claimed' && (
        <Button variant="secondary" onPress={() => setState('claimable')}>
          <ButtonText>Make it claimable again</ButtonText>
        </Button>
      )}
    </Section>
  );
}

/** The earned moments that have no card of their own yet, and the level-up screen. */
function RewardMoments() {
  const [playing, setPlaying] = useState(false);
  const [levelUp, setLevelUp] = useState<'level' | 'rank' | null>(null);

  useEffect(() => {
    if (!playing) {
      return;
    }
    const timer = setTimeout(() => setPlaying(false), EARNED_MOMENT_MS);
    return () => clearTimeout(timer);
  }, [playing]);

  return (
    <Section label="Reward moments">
      {playing ? (
        <>
          <RewardEarned label="Workout complete" xp={412}>
            <View className="gap-1">
              <ProgressBar value={0.38} tone="xp" shine label="Progress to level 5" />
              <View className="flex-row justify-between gap-2">
                <Text variant="muted">Level 4</Text>
                <Text variant="muted">1,300 / 3,500 XP</Text>
              </View>
            </View>
          </RewardEarned>
        </>
      ) : (
        <Button variant="secondary" onPress={() => setPlaying(true)}>
          <ButtonText>Play workout complete</ButtonText>
        </Button>
      )}
      <Button variant="secondary" onPress={() => setLevelUp('level')}>
        <ButtonText>Show level-up</ButtonText>
      </Button>
      <Button variant="secondary" onPress={() => setLevelUp('rank')}>
        <ButtonText>Show a rank reached</ButtonText>
      </Button>
      <LevelUpModal
        visible={levelUp !== null}
        level={levelUp === 'rank' ? 50 : 5}
        totalXp={levelUp === 'rank' ? 1_284_000 : 8000}
        rank={levelUp === 'rank' ? { id: 'gold', name: 'Gold' } : undefined}
        onDismiss={() => setLevelUp(null)}
      />
    </Section>
  );
}

function daysAgo(days: number): Date {
  return new Date(Date.now() - days * 86_400_000);
}

/** Uneven days, as training has them: a point stands where its day is. */
const LIFTS = [
  [0, 60],
  [3, 60],
  [7, 62.5],
  [10, 65],
  [31, 60],
  [35, 65],
  [38, 67.5],
  [45, 70],
].map(([day, value]) => ({ at: Date.UTC(2026, 9, 1 + day), value }));

const MUSCLE_SETS = [
  { muscle: 'CHEST', direct: 12, indirect: 0 },
  { muscle: 'LATS', direct: 9, indirect: 0 },
  { muscle: 'QUADS', direct: 6, indirect: 0 },
  { muscle: 'GLUTES', direct: 3, indirect: 6 },
  { muscle: 'TRICEPS', direct: 0, indirect: 12 },
  { muscle: 'BICEPS', direct: 0, indirect: 9 },
];

function MusclesTrained() {
  const [selected, setSelected] = useState('CHEST');
  return (
    <Section label="Muscles" note={selected}>
      <Card>
        <BodyMap muscles={MUSCLE_SETS} selected={selected} onSelect={setSelected} />
      </Card>
    </Section>
  );
}

const MONTH = { from: '2026-11-16', to: '2026-12-13' };
const YEAR = { from: '2025-12-14', to: '2026-12-13' };
const TRAINED = Array.from({ length: 121 }, (_, index) => addDays(YEAR.from, index * 3 + (index % 4)));

/** A month to read, and a year to look at. */
function DaysTrained() {
  const [selected, setSelected] = useState(TRAINED[118]);
  return (
    <Section label="Days trained" note={selected}>
      {[MONTH, YEAR].map((span) => (
        <Card key={span.from}>
          <TrainingCalendar
            span={span}
            trained={TRAINED.filter((day) => day >= span.from && day <= span.to)}
            selected={selected}
            onSelect={setSelected}
            label="Trained about every third day."
          />
        </Card>
      ))}
    </Section>
  );
}

function ChartOverTime() {
  const [selected, setSelected] = useState(LIFTS.length - 1);
  return (
    <Section label="Over time">
      <Card>
        <Text variant="stat">{LIFTS[selected].value} kg</Text>
        <LineChart
          points={LIFTS}
          unit="kg"
          formatTick={(value) => `${value} kg`}
          from="1 Oct"
          to="15 Nov"
          selected={selected}
          onSelect={setSelected}
          label="Heaviest set: 60 kg on 1 Oct, 70 kg on 15 Nov."
        />
      </Card>
    </Section>
  );
}
