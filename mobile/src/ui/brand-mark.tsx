import { View } from 'react-native';
import Svg, { G, Path, Rect } from 'react-native-svg';
import { useCSSVariable } from 'uniwind';

/** The four-point star of the reward layer, in a 16-unit box. Sparkles draw the same shape. */
export const SPARKLE_PATH =
  'M8 0C8.6 5 11 7.4 16 8 11 8.6 8.6 11 8 16 7.4 11 5 8.6 0 8 5 7.4 7.4 5 8 0Z';

/**
 * The HeroWeight mark on its primary square: a dumbbell tilted upwards with two sparkles. The app
 * icon and the splash image are the same drawing, made by `scripts/render-brand.mjs`; change both
 * together.
 */
function BrandMark({ size = 64 }: { size?: number }) {
  const colour = useCSSVariable('--color-primary-foreground');
  return (
    <View
      accessibilityRole="image"
      accessibilityLabel="HeroWeight"
      className="overflow-hidden bg-primary"
      style={{ width: size, height: size, borderRadius: size * 0.225 }}>
      <Svg
        width={size}
        height={size}
        viewBox="0 0 1024 1024"
        fill={typeof colour === 'string' ? colour : undefined}>
        <G transform="rotate(-45 512 512)">
          <Rect x={168} y={478} width={688} height={68} rx={34} />
          <Rect x={200} y={392} width={76} height={240} rx={34} />
          <Rect x={300} y={332} width={88} height={360} rx={36} />
          <Rect x={636} y={332} width={88} height={360} rx={36} />
          <Rect x={748} y={392} width={76} height={240} rx={34} />
        </G>
        <Path transform="translate(208 208) scale(11)" d={SPARKLE_PATH} />
        <Path transform="translate(658 658) scale(6.25)" d={SPARKLE_PATH} />
      </Svg>
    </View>
  );
}

export { BrandMark };
