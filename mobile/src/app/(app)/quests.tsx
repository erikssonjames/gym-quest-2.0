import { Fragment } from 'react';

import { formatCount, formatNumber } from '@/lib/format';
import type { Quest } from '@/quests/api';
import { useQuestBoard } from '@/quests/claim';
import { earlierQuestView, questKey, questView, readyCount } from '@/quests/labels';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { StreakChip } from '@/ui/game/chips';
import { QuestCard, QuestRow } from '@/ui/game/quest-card';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/** How many of these wait to be claimed, or nothing when none does. */
function toClaim(quests: Quest[]): string | undefined {
  const ready = quests.filter((quest) => quest.state === 'CLAIMABLE').length;
  return ready > 0 ? `${formatNumber(ready)} to claim` : undefined;
}

/**
 * Every quest the player has: today's, this week's, the journey and the skill quests, each as its
 * full card with the claim on it. Quests of a day or week that is over, and that were done, come
 * first for as long as their reward can still be claimed. A skill quest is proven with a video, so
 * it is a line that opens its own screen.
 */
export default function QuestsScreen() {
  const { quests, board, claim, celebrating } = useQuestBoard();

  if (!board) {
    return quests.isError ? (
      <ErrorState error={quests.error} onRetry={() => quests.refetch()} />
    ) : (
      <Loading label="Loading your quests" />
    );
  }

  // One card glows: the first reward that is waiting, and none while one is being celebrated.
  const listed = [...board.earlier, ...board.today.quests, ...board.week.quests, ...board.journey.quests];
  const firstReady = celebrating ? undefined : listed.find((quest) => quest.state === 'CLAIMABLE');
  const card = (quest: Quest, earlier = false) => (
    <QuestCard
      key={questKey(quest)}
      {...(earlier ? earlierQuestView(quest) : questView(quest))}
      glow={firstReady !== undefined && questKey(firstReady) === questKey(quest)}
      claiming={claim.isPending && claim.variables !== undefined && questKey(claim.variables) === questKey(quest)}
      onClaim={() => claim.mutate(quest)}
    />
  );
  const { journey } = board;
  const ready = readyCount(board);

  return (
    <Screen>
      <ScreenHeader
        title="Quests"
        subtitle={
          ready > 0
            ? `${formatCount(ready, 'reward')} to claim.`
            : 'Finish a quest, then claim its reward.'
        }
        backTo="/"
        accessory={<StreakChip weeks={board.streakWeeks} />}
      />

      <ErrorNotice error={claim.error} />

      {board.earlier.length > 0 && (
        <Section label="Still to claim" icon="reward" tone="xp">
          {board.earlier.map((quest) => card(quest, true))}
        </Section>
      )}

      <Section
        label="Today's quests"
        icon="quests"
        tone="xp"
        note={toClaim(board.today.quests)}>
        {board.today.quests.map((quest) => card(quest))}
      </Section>

      <Section
        label="Weekly quests"
        icon="countDays"
        tone="xp"
        note={toClaim(board.week.quests)}>
        {board.week.quests.map((quest) => card(quest))}
      </Section>

      <Section label="Journey" icon="rank" tone="xp" note={toClaim(journey.quests)}>
        {journey.quests.map((quest) => card(quest))}
        <Text variant="muted" className="px-1">
          {journey.done === journey.total
            ? `All ${formatNumber(journey.total)} done`
            : `${formatNumber(journey.done)} of ${formatNumber(journey.total)} done`}
        </Text>
      </Section>

      {board.skill.length > 0 && (
        <Section label="Skill quests" icon="video" tone="xp" note={toClaim(board.skill)}>
          <Card size="flush">
            {board.skill.map((quest, index) => (
              <Fragment key={questKey(quest)}>
                {index > 0 && <Divider />}
                <QuestRow
                  {...questView(quest)}
                  href={{ pathname: '/quests/[id]', params: { id: quest.id } }}
                />
              </Fragment>
            ))}
          </Card>
        </Section>
      )}
    </Screen>
  );
}
