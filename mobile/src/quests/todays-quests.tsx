import { Fragment } from 'react';

import { formatNumber } from '@/lib/format';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ClaimBanner } from '@/ui/game/claim-banner';
import { QuestRow } from '@/ui/game/quest-card';
import { ListRow } from '@/ui/list-row';
import { Section } from '@/ui/screen';

import { useQuests } from './api';
import { questKey, questView, readyQuests } from './labels';

/**
 * Today's quests as a list card, for the Train screen: one line each, leading to the quests
 * screen, where rewards are claimed. Nothing is shown until the backend has answered once; after
 * that the answer kept on the phone is enough.
 */
export function TodaysQuests() {
  const { data: board } = useQuests();
  if (!board) {
    return null;
  }
  const { quests } = board.today;
  const done = quests.filter((quest) => quest.state !== 'OPEN').length;
  return (
    <Section
      label="Today's quests"
      icon="quests"
      tone="xp"
      note={`${formatNumber(done)} of ${formatNumber(quests.length)} done`}>
      <Card size="flush" className="overflow-hidden">
        {quests.map((quest) => (
          <Fragment key={questKey(quest)}>
            <QuestRow {...questView(quest)} href="/quests" />
            <Divider />
          </Fragment>
        ))}
        <ListRow href="/quests" title="All quests" subtitle="This week's, the journey and skill quests" />
      </Card>
    </Section>
  );
}

/** The rewards that wait, from any quest on the board, as the call to claim them. Nothing when none does. */
export function RewardsToClaim() {
  const { data: board } = useQuests();
  const ready = board ? readyQuests(board) : [];
  if (ready.length === 0) {
    return null;
  }
  return (
    <ClaimBanner
      count={ready.length}
      xp={ready.reduce((sum, quest) => sum + quest.xp, 0)}
      href="/quests"
    />
  );
}
