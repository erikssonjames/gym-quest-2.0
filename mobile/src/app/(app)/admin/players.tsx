import { Fragment, useState } from 'react';

import { useFindPlayers } from '@/moderation/api';
import { IconTile } from '@/ui/app-icon';
import { Badge, BadgeText } from '@/ui/badge';
import { Card } from '@/ui/card';
import { Divider } from '@/ui/divider';
import { ErrorNotice } from '@/ui/error-notice';
import { ListRow } from '@/ui/list-row';
import { Screen, ScreenHeader } from '@/ui/screen';
import { SearchField } from '@/ui/search-field';
import { EmptyState } from '@/ui/states';

/**
 * For admins: finds a player by the start of their username, to look at how they have fared and to
 * sanction them. A player in the review queue is one tap from there; this is the way to everyone
 * else.
 */
export default function PlayersScreen() {
  const [search, setSearch] = useState('');
  // A username is letters, digits and underscores. Anything else cannot be part of one.
  const username = search.trim().replace(/^@/, '').replace(/[^A-Za-z0-9_]/g, '');
  const players = useFindPlayers(username);
  const found = username ? (players.data ?? []) : [];

  return (
    <Screen>
      <ScreenHeader
        title="Players"
        subtitle="Find a player by their username."
        backTo="/admin/reviews"
      />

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
          found.map((player, index) => (
            <Fragment key={player.id}>
              {index > 0 && <Divider />}
              <ListRow
                href={{ pathname: '/admin/player/[id]', params: { id: player.id } }}
                leading={<IconTile name="profile" />}
                title={`@${player.username}`}
                subtitle={player.displayName}
                trailing={
                  player.banned ? (
                    <Badge variant="neutral">
                      <BadgeText>Banned</BadgeText>
                    </Badge>
                  ) : undefined
                }
              />
            </Fragment>
          ))
        )}
      </Card>
    </Screen>
  );
}
