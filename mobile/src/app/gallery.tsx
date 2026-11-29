import { useEffect, useState } from 'react';
import { View } from 'react-native';
import { Uniwind } from 'uniwind';

import { IconTile, type IconName } from '@/ui/app-icon';
import { RANK_IDS } from '@/ui/art/ranks';
import { BrandMark } from '@/ui/brand-mark';
import { Button, ButtonText } from '@/ui/button';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { BadgeEmblem } from '@/ui/game/badge-emblem';
import { HeldChip, StreakChip, TierChip, XpChip } from '@/ui/game/chips';
import { LevelCard } from '@/ui/game/level-card';
import { LevelUpModal } from '@/ui/game/level-up';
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
import { ListRow, Stat } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { ProgressBar } from '@/ui/progress-bar';
import { Screen, ScreenHeader, Section } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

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

      <LevelCard level={4} totalXp={6436} xpIntoLevel={1936} xpForLevel={3500} />

      <Section label="Ranks">
        <Card>
          <View className="flex-row flex-wrap gap-3">
            {RANK_IDS.map((rank) => (
              <View key={rank} className="items-center gap-1">
                <RankEmblem rank={rank} size={64} />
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
          <Text variant="muted">Quest in progress</Text>
          <ProgressBar value={0.45} />
          <Text variant="muted">Quest claimed</Text>
          <ProgressBar value={1} tone="success" />
          <Text variant="muted">Level, badge or reward waiting</Text>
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
          <ErrorState error={new Error('Could not reach GymQuest.')} onRetry={() => undefined} />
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
