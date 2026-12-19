import { useMutation } from '@tanstack/react-query';
import { Fragment } from 'react';
import { View } from 'react-native';

import {
  chooseDivision,
  useLeaderboards,
  type Division,
  type LeaderboardSummary,
} from '@/records/api';
import { boardStanding, DIVISIONS, formatAmount, kindIcon } from '@/records/labels';
import { PlayerAvatar } from '@/social/player-avatar';
import { useExerciseLookup } from '@/training/api';
import { AppIcon, IconTile } from '@/ui/app-icon';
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
 * Every leaderboard, with who leads it and where the player stands on it, and the one thing the
 * player says about themselves here: the division they compete in. A set gets on a board with a
 * video that a reviewer accepts; that happens on the board's own screen. A player who is left out
 * reads every board like anybody else; they are only not on them.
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
            notes={[
              'A reviewer left you out, so your own sets are not ranked. You can still open every board and watch the videos on it.',
              'Account standing on Profile says why.',
            ]}
          />
        </Card>
      )}

      <Section label="Boards" icon="leaderboard" tone="record">
        <Card size="flush">
          {boards.map((board, index) => {
            const known = exercise(board.exerciseId);
            return (
              <Fragment key={board.id}>
                {index > 0 && <Divider />}
                <ListRow
                  href={{ pathname: '/leaderboards/[id]', params: { id: board.id } }}
                  leading={
                    <IconTile
                      name={kindIcon(known?.kind)}
                      tone={board.leader ? 'record' : 'neutral'}
                    />
                  }
                  title={known?.name ?? 'Leaderboard'}>
                  <Leader board={board} />
                  <Text variant="muted">{boardStanding(board, leftOut)}</Text>
                </ListRow>
              </Fragment>
            );
          })}
        </Card>
      </Section>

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
    </Screen>
  );
}

/** Who is first on a board, and with what. */
function Leader({ board }: { board: LeaderboardSummary }) {
  const { leader } = board;
  if (!leader) {
    return null;
  }
  return (
    <View className="flex-row items-center gap-1.5 py-0.5">
      <AppIcon name="leaderboard" size="sm" className="text-record" />
      <PlayerAvatar player={{ id: leader.userId, face: leader.face }} size={20} />
      <Text variant="muted" className="min-w-0 shrink font-semibold text-foreground" numberOfLines={1}>
        {leader.me ? 'You' : (leader.username ?? 'A player')}
      </Text>
      <Text variant="muted" className="font-bold text-record tabular-nums">
        {formatAmount(board.measure, leader.value)}
      </Text>
    </View>
  );
}
