import { Fragment } from 'react';

import { formatCount } from '@/lib/format';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { QuestRow } from '@/ui/game/quest-card';
import { ListRow } from '@/ui/list-row';
import { Section } from '@/ui/screen';

import { useQuests } from './api';
import { questKey, questView, readyCount } from './labels';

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
  const ready = readyCount(board);
  return (
    <Section label="Today's quests">
      <Card size="flush">
        {board.today.quests.map((quest) => (
          <Fragment key={questKey(quest)}>
            <QuestRow {...questView(quest)} href="/quests" />
            <Divider />
          </Fragment>
        ))}
        <ListRow
          href="/quests"
          title="All quests"
          subtitle={ready > 0 ? `${formatCount(ready, 'reward')} to claim` : undefined}
        />
      </Card>
    </Section>
  );
}
