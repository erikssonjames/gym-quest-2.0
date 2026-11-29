import { Fragment } from 'react';
import { View } from 'react-native';

import { formatNumber } from '@/lib/format';
import { useProgression } from '@/progression/api';
import { skillOf } from '@/progression/labels';
import { PlayerLevelCard } from '@/progression/player-level-card';
import { useBadges, useQuests } from '@/quests/api';
import { badgeView } from '@/quests/labels';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { BadgeRow, SkillRow } from '@/ui/game/rows';
import { Stat } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * Progress: the level, the rank, the streak, the skills and the badges. The streak and the badges
 * come from their own requests and are left out until those have answered once.
 */
export default function ProgressScreen() {
  const progression = useProgression();
  const quests = useQuests();
  const badges = useBadges();

  if (!progression.data) {
    return progression.isError ? (
      <ErrorState error={progression.error} onRetry={() => progression.refetch()} />
    ) : (
      <Loading label="Loading your progress" />
    );
  }
  const { rank, nextRank, totalLevel, skills } = progression.data;

  return (
    <Screen>
      <ScreenHeader title="Progress" />

      <PlayerLevelCard />

      <Card>
        <View className="flex-row gap-3">
          <Stat value={rank.name} label="Rank" />
          <Stat value={formatNumber(totalLevel)} label="Total level" />
          {quests.data && <Stat value={formatNumber(quests.data.streakWeeks)} label="Week streak" />}
        </View>
        {nextRank && (
          <Text variant="muted">
            {nextRank.name} at level {formatNumber(nextRank.level)}
          </Text>
        )}
      </Card>

      <Section label="Skills">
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

      {badges.data && badges.data.length > 0 && (
        <Section label="Badges">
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
