import { Fragment } from 'react';

import { Divider } from '@/ui/divider';
import { ListRow } from '@/ui/list-row';

import type { PlayerCard } from './api';
import { cardDetail, playerName } from './labels';
import { PlayerAvatar } from './player-avatar';

/**
 * The inside of a list card of players: a row per player that opens their page, led by their face
 * with the emblem of their rank on it, with their level and rank and whether the reader follows
 * them. Put it in a `Card size="flush"`.
 */
function PlayerList({ players }: { players: PlayerCard[] }) {
  return (
    <>
      {players.map((player, index) => (
        <Fragment key={player.id}>
          {index > 0 && <Divider />}
          <ListRow
            href={{ pathname: '/players/[id]', params: { id: player.id } }}
            leading={<PlayerAvatar player={player} size={44} rank={player.rankId} />}
            title={playerName(player)}
            subtitle={cardDetail(player)}
          />
        </Fragment>
      ))}
    </>
  );
}

export { PlayerList };
