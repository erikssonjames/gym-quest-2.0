import { useMemo } from 'react';
import { View } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import { rankArt } from '@/ui/art/ranks';
import { ART_BOX } from '@/ui/art/shapes';

type RankEmblemProps = {
  /** The rank's stable name, as the backend sends it: `bronze`. */
  rank: string;
  /** How wide and tall it is drawn. 40 leads a row, as an icon tile does. */
  size?: number;
};

/**
 * The emblem of a rank: a shield in the material the rank is named after, with more on it the
 * higher the rank. It is decoration: the rank's name always stands next to it as text, so a screen
 * reader passes it by. A rank this build has no emblem for gets the plain shield.
 */
function RankEmblem({ rank, size = 40 }: RankEmblemProps) {
  const shapes = useMemo(() => rankArt(rank), [rank]);
  return (
    <View
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants"
      aria-hidden
      style={{ width: size, height: size }}>
      <Svg width={size} height={size} viewBox={`0 0 ${ART_BOX} ${ART_BOX}`}>
        {shapes.map((shape, index) => (
          <Path key={index} d={shape.d} fill={shape.fill} />
        ))}
      </Svg>
    </View>
  );
}

export { RankEmblem };
