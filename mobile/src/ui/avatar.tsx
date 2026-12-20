import { Image } from 'expo-image';
import { useState } from 'react';
import { View } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import type { Avatar as Drawing } from '@/ui/art/avatars';
import { ART_BOX } from '@/ui/art/shapes';

import { RankEmblem } from './game/rank-emblem';

type AvatarProps = {
  /** The drawn avatar, shown while there is no picture, and when one cannot be loaded. */
  drawing: Drawing;
  /** The address of the player's own picture. */
  picture?: string;
  portrait?: number;
  overlay?: React.ReactNode;
  /** How wide and tall it is drawn. 40 leads a row, as an icon tile does. */
  size?: number;
  /** The player's rank, as a small emblem on the corner. */
  rank?: string;
};

/**
 * Who a player is, at a glance: their picture or their drawn avatar in a disc. It is decoration:
 * the player's name always stands next to it as text, so a screen reader passes it by.
 */
function Avatar({ drawing, picture, portrait, overlay, size = 40, rank }: AvatarProps) {
  const [failed, setFailed] = useState<string>();
  const emblem = Math.round(size * 0.5);
  return (
    <View
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      aria-hidden
      style={{ width: size, height: size }}>
      <View className="overflow-hidden rounded-full bg-secondary" style={{ width: size, height: size }}>
        {picture && picture !== failed ? (
          <Image
            source={{ uri: picture }}
            style={{ width: size, height: size }}
            contentFit="cover"
            transition={120}
            onError={() => setFailed(picture)}
          />
        ) : portrait ? (
          <>
            <Image source={portrait} style={{ width: size, height: size }} contentFit="cover" />
            {overlay}
          </>
        ) : (
          <Svg
            width={size}
            height={size}
            viewBox={`0 0 ${ART_BOX} ${ART_BOX}`}
            style={{ backgroundColor: drawing.ground }}>
            {drawing.shapes.map((shape, index) => (
              <Path key={index} d={shape.d} fill={shape.fill} />
            ))}
          </Svg>
        )}
      </View>
      {rank && (
        <View className="absolute" style={{ right: -emblem * 0.28, bottom: -emblem * 0.2 }}>
          <RankEmblem rank={rank} size={emblem} />
        </View>
      )}
    </View>
  );
}

export { Avatar };
