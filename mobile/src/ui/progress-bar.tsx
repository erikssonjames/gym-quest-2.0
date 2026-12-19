import { tva, type VariantProps } from '@gluestack-ui/utils/nativewind-utils';
import { useEffect } from 'react';
import { View } from 'react-native';
import Animated, {
  Easing,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withTiming,
} from 'react-native-reanimated';

import { clampFraction } from '@/lib/format';

const trackStyle = tva({
  base: 'overflow-hidden rounded-full bg-secondary',
  variants: {
    size: {
      /** Inside a list row. */
      sm: 'h-1.5',
      md: 'h-2',
      /** The level card. */
      lg: 'h-2.5',
    },
  },
});

const fillStyle = tva({
  base: 'h-full overflow-hidden rounded-full',
  variants: {
    /** What kind of progress this is. */
    tone: {
      /** A quest that is still open. */
      primary: 'bg-primary',
      /** A level, a badge, or a quest whose reward is waiting. */
      xp: 'bg-xp',
      /** A quest that is complete and claimed. */
      success: 'bg-success',
    },
  },
});

/** How long the fill takes to reach a new value, and the shine to cross it. */
const GROW_MS = 500;
const SHINE_MS = 700;

type ProgressBarProps = VariantProps<typeof trackStyle> &
  VariantProps<typeof fillStyle> & {
    /** From 0 to 1. Anything outside is clamped. */
    value: number;
    /** Sweeps one shine across the fill when it turns true: the moment a reward is paid. */
    shine?: boolean;
    /**
     * Colours of its own, for a bar on a surface that has its own: the card of a rank. Anywhere
     * else the tone says it.
     */
    colours?: { fill: string; track: string };
    /** What the bar measures, for a screen reader. The numbers belong in text next to the bar. */
    label?: string;
    className?: string;
  };

/**
 * A thin bar showing how far along something is. The bar alone is not enough: put the numbers
 * under or beside it in `muted`.
 */
function ProgressBar({
  value,
  tone = 'primary',
  size = 'md',
  shine = false,
  colours,
  label,
  className,
}: ProgressBarProps) {
  const target = clampFraction(value);
  const reduceMotion = useReducedMotion();
  const fraction = useSharedValue(target);
  const sweep = useSharedValue(0);

  useEffect(() => {
    fraction.set(
      reduceMotion
        ? target
        : withTiming(target, { duration: GROW_MS, easing: Easing.out(Easing.cubic) })
    );
  }, [fraction, reduceMotion, target]);

  useEffect(() => {
    if (shine && !reduceMotion) {
      sweep.set(0);
      sweep.set(withTiming(1, { duration: SHINE_MS, easing: Easing.inOut(Easing.ease) }));
    }
  }, [reduceMotion, shine, sweep]);

  const fill = useAnimatedStyle(() => ({ width: `${fraction.get() * 100}%` }));
  // The band is half as wide as the fill and travels from just before its start to just past its end.
  const band = useAnimatedStyle(() => {
    const progress = sweep.get();
    return {
      opacity: progress > 0 && progress < 1 ? 0.6 : 0,
      transform: [{ translateX: `${-100 + progress * 300}%` }, { skewX: '-20deg' }],
    };
  });

  return (
    <View
      accessibilityRole="progressbar"
      accessibilityLabel={label}
      accessibilityValue={{ min: 0, max: 100, now: Math.round(target * 100) }}
      className={trackStyle({ size, class: className })}
      style={colours && { backgroundColor: colours.track }}>
      <Animated.View className={fillStyle({ tone })} style={[fill, colours && { backgroundColor: colours.fill }]}>
        {shine && <Animated.View className="h-full w-1/2 bg-shine" style={band} />}
      </Animated.View>
    </View>
  );
}

export { ProgressBar };
