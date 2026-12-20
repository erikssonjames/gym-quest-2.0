import { apiBaseUrl } from '@/api/context';
import { portraitFor } from '@/cosmetics/catalog';
import type { components } from '@/api/schema';
import { effects } from '@/cosmetics/portrait-effects';
import { PortraitFrame } from '@/cosmetics/portrait-frame';
import { PortraitMotion } from '@/cosmetics/portrait-motion';
import { avatarOf } from '@/ui/art/avatars';
import { Avatar } from '@/ui/avatar';

export type Face = components['schemas']['Face'];

type PlayerAvatarProps = {
  /** The player. One kept on the phone from before there were faces has none. */
  player: { id: string; face?: Face };
  size?: number;
  /** Opt in only on detail screens and celebrations. */
  animated?: boolean;
  /** The rank to show on the corner, where the row does not show it otherwise. */
  rank?: string;
};

/** The address of a picture. It can be read without signing in, and never shows another picture. */
export function pictureAddress(pictureId: string): string {
  return `${apiBaseUrl}/api/v1/pictures/${pictureId}`;
}

/** A player's face: their own picture, the avatar they chose, or the one their id picks. */
export function PlayerAvatar({ player, size = 40, rank, animated = false }: PlayerAvatarProps) {
  const { face } = player;
  const effect = face?.avatar && !face.pictureId ? effects[face.avatar] : undefined;
  return (
    <Avatar
      drawing={avatarOf(face?.avatar, player.id)}
      portrait={portraitFor(face?.avatar)?.source}
      overlay={
        effect && (
          <>
            {animated && <PortraitMotion key={face?.avatar} effect={effect} size={size} />}
            <PortraitFrame color={effect.color} size={size} />
          </>
        )
      }
      picture={face?.pictureId ? pictureAddress(face.pictureId) : undefined}
      size={size}
      rank={rank}
    />
  );
}
