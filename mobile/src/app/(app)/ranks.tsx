import { Fragment } from 'react';

import { formatNumber } from '@/lib/format';
import { useProgression } from '@/progression/api';
import { Badge, BadgeText } from '@/ui/badge';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { RankEmblem } from '@/ui/game/rank-emblem';
import { ListRow } from '@/ui/list-row';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * Every rank there is, from the first to the last, each with its emblem and the overall level it
 * begins at, and where the player stands among them. The ranks are the backend's: an answer kept
 * on the phone from before it listed them shows the player's own rank and the next.
 */
export default function RanksScreen() {
  const progression = useProgression();

  if (!progression.data) {
    return progression.isError ? (
      <ErrorState error={progression.error} onRetry={() => progression.refetch()} />
    ) : (
      <Loading label="Loading the ranks" />
    );
  }
  const { rank, nextRank, level } = progression.data;
  const ranks = progression.data.ranks ?? (nextRank ? [rank, nextRank] : [rank]);

  return (
    <Screen>
      <ScreenHeader
        title="Ranks"
        subtitle={`Your overall level decides your rank. You are level ${formatNumber(level)}.`}
        backTo="/progress"
      />

      <Card size="flush">
        {ranks.map((step, index) => {
          const reached = step.level <= level;
          return (
            <Fragment key={step.id}>
              {index > 0 && <Divider />}
              <ListRow
                leading={<RankEmblem rank={step.id} size={48} dull={!reached} />}
                title={step.name}
                quiet={!reached}
                subtitle={
                  step.level <= 1
                    ? 'Where everybody starts'
                    : `From level ${formatNumber(step.level)}`
                }
                trailing={
                  step.id === rank.id ? (
                    <Badge variant="xp">
                      <BadgeText>Your rank</BadgeText>
                    </Badge>
                  ) : reached ? (
                    <Text variant="muted">Reached</Text>
                  ) : undefined
                }
              />
            </Fragment>
          );
        })}
      </Card>
    </Screen>
  );
}
