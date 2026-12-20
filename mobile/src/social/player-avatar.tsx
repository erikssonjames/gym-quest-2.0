import { apiBaseUrl } from '@/api/context';
import { portraitFor } from '@/cosmetics/catalog';
import type { components } from '@/api/schema';
import { avatarOf } from '@/ui/art/avatars';
import { Avatar } from '@/ui/avatar';

export type Face = components['schemas']['Face'];

type PlayerAvatarProps = {
  /** The player. One kept on the phone from before there were faces has none. */
  player: { id: string; face?: Face };
  size?: number;
  /** The rank to show on the corner, where the row does not show it otherwise. */
  rank?: string;
};

/** The address of a picture. It can be read without signing in, and never shows another picture. */
export function pictureAddress(pictureId: string): string {
  return `${apiBaseUrl}/api/v1/pictures/${pictureId}`;
}

/** A player's face: their own picture, the avatar they chose, or the one their id picks. */
export function PlayerAvatar({ player, size, rank }: PlayerAvatarProps) {
  const { face } = player;
  return (
    <Avatar
      drawing={avatarOf(face?.avatar, player.id)}
      portrait={portraitFor(face?.avatar)?.source}
      picture={face?.pictureId ? pictureAddress(face.pictureId) : undefined}
      size={size}
      rank={rank}
    />
  );
}
