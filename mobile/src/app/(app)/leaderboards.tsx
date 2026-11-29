import { useMutation } from '@tanstack/react-query';
import { Fragment } from 'react';

import { chooseDivision, useLeaderboards, type Division } from '@/records/api';
import { boardStanding, DIVISIONS, kindIcon } from '@/records/labels';
import { useExerciseLookup } from '@/training/api';
import { IconTile } from '@/ui/app-icon';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { NoteList } from '@/ui/note-list';
import { Loading, Screen, ScreenHeader, Section } from '@/ui/screen';
import { Segmented } from '@/ui/segmented';
import { ErrorState } from '@/ui/states';
import { Text } from '@/ui/text';

/**
 * Every leaderboard, with where the player stands on each, and the one thing the player says
 * about themselves here: the division they compete in. A set gets on a board with a video that a
 * reviewer accepts; that happens on the board's own screen.
 */
export default function LeaderboardsScreen() {
  const overview = useLeaderboards();
  const exercise = useExerciseLookup();
  const compete = useMutation({ mutationFn: (division: Division) => chooseDivision(division) });

  if (!overview.data) {
    return overview.isError ? (
      <ErrorState error={overview.error} onRetry={() => overview.refetch()} />
    ) : (
      <Loading label="Loading the leaderboards" />
    );
  }
  const { division, leftOut, boards } = overview.data;

  return (
    <Screen>
      <ScreenHeader
        title="Leaderboards"
        subtitle="A set gets on a leaderboard when a reviewer has seen it on video."
        backTo="/progress"
      />

      {leftOut && (
        <Card>
          <NoteList
            notes={['You are left out of leaderboards. Account standing on Profile says why.']}
          />
        </Card>
      )}

      <Section label="Your division">
        <ErrorNotice error={compete.error} />
        <Card>
          <Segmented
            label="Your division"
            options={DIVISIONS}
            // The choice shows at once; the backend's answer confirms it or puts it back.
            value={compete.isPending && compete.variables ? compete.variables : division}
            onChange={(chosen) => compete.mutate(chosen)}
            isDisabled={compete.isPending}
          />
          <Text variant="muted">
            {"Everybody is ranked on the open boards. Choose Women to be ranked on the women's boards as well."}
          </Text>
        </Card>
      </Section>

      <Section label="Boards">
        <Card size="flush">
          {boards.map((board, index) => {
            const known = exercise(board.exerciseId);
            return (
              <Fragment key={board.id}>
                {index > 0 && <Divider />}
                <ListRow
                  href={{ pathname: '/leaderboards/[id]', params: { id: board.id } }}
                  leading={<IconTile name={kindIcon(known?.kind)} tone={board.entry ? 'primary' : 'neutral'} />}
                  title={known?.name ?? 'Leaderboard'}
                  subtitle={boardStanding(board, leftOut)}
                />
              </Fragment>
            );
          })}
        </Card>
      </Section>
    </Screen>
  );
}
