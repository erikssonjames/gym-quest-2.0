import { useMemo } from 'react';
import { View } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import { dullRankArt, rankArt } from '@/ui/art/ranks';
import { ART_BOX } from '@/ui/art/shapes';

type RankEmblemProps = {
  /** The rank's stable name, as the backend sends it: `bronze`. */
  rank: string;
  /** How wide and tall it is drawn. 40 leads a row, as an icon tile does. */
  size?: number;
  /** The rank is not reached yet: the emblem loses its colour and steps back. */
  dull?: boolean;
};

/**
 * The emblem of a rank: a shield in the material the rank is named after, with more on it the
 * higher the rank. It is decoration: the rank's name always stands next to it as text, so a screen
 * reader passes it by. A rank that is not reached yet is `dull`. A rank this build has no
 * emblem for gets the plain shield.
 */
function RankEmblem({ rank, size = 40, dull = false }: RankEmblemProps) {
  const shapes = useMemo(() => (dull ? dullRankArt(rank) : rankArt(rank)), [dull, rank]);
  return (
    <View
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      aria-hidden
      style={{ width: size, height: size, opacity: dull ? 0.45 : 1 }}>
      <Svg width={size} height={size} viewBox={`0 0 ${ART_BOX} ${ART_BOX}`}>
        {shapes.map((shape, index) => (
          <Path key={index} d={shape.d} fill={shape.fill} />
        ))}
      </Svg>
    </View>
  );
}

export { RankEmblem };
