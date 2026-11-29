import { useState } from 'react';

import { useFindPlayers } from '@/social/api';
import { PlayerList } from '@/social/player-list';
import { Card } from '@/ui/card';
import { ErrorNotice } from '@/ui/error-notice';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SearchField } from '@/ui/search-field';
import { EmptyState } from '@/ui/states';

/**
 * Finds other players by the start of their username. A row opens the player's page, where they
 * can be followed. Somebody on the other side of a block is not found.
 */
export default function PlayersScreen() {
  const [search, setSearch] = useState('');
  // A username is letters, digits and underscores. Anything else cannot be part of one.
  const username = search.trim().replace(/^@/, '').replace(/[^A-Za-z0-9_]/g, '');
  const players = useFindPlayers(username);
  const found = username ? (players.data ?? []) : [];

  return (
    <Screen>
      <ScreenHeader title="Find players" subtitle="Search by username." backTo="/feed" />

      <SearchField value={search} onChangeText={setSearch} label="Search usernames" />

      <ErrorNotice error={players.error} />

      <Card size="flush">
        {found.length === 0 ? (
          <EmptyState
            icon="players"
            title={username && players.isSuccess ? 'No player by that name' : 'Type a username'}
            line={
              username && players.isSuccess
                ? 'Usernames are found by how they start.'
                : 'The first letters are enough.'
            }
          />
        ) : (
          <PlayerList players={found} />
        )}
      </Card>
    </Screen>
  );
}
