import { useLocalSearchParams } from 'expo-router';

import { useConnections, usePlayerPage } from '@/social/api';
import { playerName } from '@/social/labels';
import { PlayerList } from '@/social/player-list';
import { Card } from '@/ui/card';
import { Loading, Screen, ScreenHeader } from '@/ui/screen';
import { EmptyState, ErrorState } from '@/ui/states';

/**
 * Who follows a player, or whom they follow, the latest first. Reached from the two counts on a
 * player's page, and only shown to somebody who may read that player's posts.
 */
export default function ConnectionsScreen() {
  const { id, list } = useLocalSearchParams<{ id: string; list: string }>();
  const which = list === 'following' ? 'following' : 'followers';
  const page = usePlayerPage(id);
  const players = useConnections(id, which);

  if (!players.data) {
    return players.isError ? (
      <ErrorState error={players.error} onRetry={() => players.refetch()} />
    ) : (
      <Loading label="Loading the players" />
    );
  }
  const subtitle = !page.data
    ? undefined
    : which === 'followers'
      ? `Who follows ${page.data.me ? 'you' : playerName(page.data)}.`
      : page.data.me
        ? 'Whom you follow.'
        : `Whom ${playerName(page.data)} follows.`;

  return (
    <Screen>
      <ScreenHeader
        title={which === 'followers' ? 'Followers' : 'Following'}
        subtitle={subtitle}
        backTo={{ pathname: '/players/[id]', params: { id } }}
      />

      <Card size="flush">
        {players.data.length === 0 ? (
          <EmptyState
            icon="players"
            title="Nobody yet"
            line={which === 'followers' ? 'Nobody follows this account yet.' : 'This account follows nobody yet.'}
          />
        ) : (
          <PlayerList players={players.data} />
        )}
      </Card>
    </Screen>
  );
}
