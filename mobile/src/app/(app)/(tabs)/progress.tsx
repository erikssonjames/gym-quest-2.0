import { Fragment } from 'react';
import { View } from 'react-native';

import { useMe } from '@/auth/api';
import { formatCount, formatNumber } from '@/lib/format';
import { useMembership } from '@/membership/api';
import { useProgression } from '@/progression/api';
import { skillOf } from '@/progression/labels';
import { PlayerLevelCard } from '@/progression/player-level-card';
import { useBadges, useQuests } from '@/quests/api';
import { badgeView } from '@/quests/labels';
import { useTierMoment } from '@/quests/tier-moment';
import { useRecords } from '@/records/api';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { RankEmblem } from '@/ui/game/rank-emblem';
import { RewardEarned } from '@/ui/game/reward';
import { BadgeRow, HeldXpRow, SkillRow } from '@/ui/game/rows';
import { ListRow, Stat } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';
import { useSeeing } from '@/unread/seen';
import { useProgressMark } from '@/unread/use-unread';

/**
 * Progress: the level, what is held of it, the rank, the streak, the skills, the way to the
 * records and the leaderboards, and the badges. The streak and the badges come from their own
 * requests and are left out until those have answered once. A badge whose tier the player has not
 * seen yet gets its earned moment here, above the list, the first time the screen is in front.
 */
export default function ProgressScreen() {
  const progression = useProgression();
  const quests = useQuests();
  const badges = useBadges();
  const records = useRecords();
  const membership = useMembership();
  const userId = useMe().data?.id;
  const reached = useTierMoment(userId, badges.data);
  useSeeing('progress', userId, useProgressMark());

  if (!progression.data) {
    return progression.isError ? (
      <ErrorState error={progression.error} onRetry={() => progression.refetch()} />
    ) : (
      <Loading label="Loading your progress" />
    );
  }
  const { rank, nextRank, totalLevel, skills, heldXp } = progression.data;

  return (
    <Screen>
      <ScreenHeader title="Progress" />

      <PlayerLevelCard />

      {heldXp > 0 && (
        <Card size="flush">
          <HeldXpRow detail="Waits for a reviewer. Not part of your levels yet." xp={heldXp} />
        </Card>
      )}

      <Card size="flush">
        <ListRow
          href="/ranks"
          leading={<RankEmblem rank={rank.id} size={48} />}
          title={rank.name}
          subtitle={
            nextRank
              ? `${nextRank.name} at level ${formatNumber(nextRank.level)}`
              : 'The highest rank there is'
          }
        />
      </Card>

      <Card>
        <View className="flex-row gap-3">
          <Stat value={formatNumber(totalLevel)} label="Total level" />
          {quests.data && <Stat value={formatNumber(quests.data.streakWeeks)} label="Week streak" />}
        </View>
      </Card>

      <Section label="Skills" icon="countSkills" tone="xp">
        <Card size="flush">
          {skills.map((skill, index) => {
            const { label, icon } = skillOf(skill.skill);
            return (
              <Fragment key={skill.skill}>
                {index > 0 && <Divider />}
                <SkillRow
                  icon={icon}
                  name={label}
                  level={skill.level}
                  xpIntoLevel={skill.xpIntoLevel}
                  xpForLevel={skill.xpForLevel}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>

      <Section label="Records" icon="personalRecord" tone="record">
        <Card size="flush">
          <ListRow
            href="/records"
            leading={<IconTile name="personalRecord" tone="record" />}
            title="Personal records"
            subtitle={
              records.data
                ? records.data.length > 0
                  ? `Your best in ${formatCount(records.data.length, 'exercise')}`
                  : 'Your best set of every exercise'
                : undefined
            }
          />
          <Divider />
          <ListRow
            href="/reports"
            leading={<IconTile name="weeklyReport" tone="record" />}
            title="Weekly reports"
            subtitle="What each week you trained came to"
          />
          {membership.data?.shown && (
            <>
              <Divider />
              <ListRow
                href="/analysis"
                leading={<IconTile name="analysis" tone="record" />}
                title="Training analysis"
                subtitle={
                  membership.data.active
                    ? 'Periods, muscles and where it is going'
                    : 'Part of HeroWeight Plus'
                }
              />
            </>
          )}
          <Divider />
          <ListRow
            href="/leaderboards"
            leading={<IconTile name="leaderboard" tone="record" />}
            title="Leaderboards"
            subtitle="Sets a reviewer has seen on video"
          />
        </Card>
      </Section>

      {badges.data && badges.data.length > 0 && (
        <Section label="Badges" icon="rank" tone="xp">
          {reached && reached.tierXp !== undefined && (
            <RewardEarned
              key={`${reached.id}:${reached.tier}`}
              label={`Tier ${formatNumber(reached.tier)} unlocked`}
              xp={reached.tierXp}>
              <Text variant="muted">{reached.name}</Text>
            </RewardEarned>
          )}
          <Card size="flush">
            {badges.data.map((badge, index) => (
              <Fragment key={badge.id}>
                {index > 0 && <Divider />}
                <BadgeRow {...badgeView(badge)} />
              </Fragment>
            ))}
          </Card>
        </Section>
      )}
    </Screen>
  );
}
