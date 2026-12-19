import { useEffect, useState } from 'react';
import { Platform, StyleSheet, View, type ViewStyle } from 'react-native';
import Animated, {
  cancelAnimation,
  Easing,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withDelay,
  withRepeat,
  withSequence,
  withTiming,
} from 'react-native-reanimated';
import Svg, { Path } from 'react-native-svg';
import { useCSSVariable, useUniwind } from 'uniwind';

import { countUpValue } from '@/lib/count-up';
import { formatXpAmount } from '@/lib/format';
import { successHaptic } from '@/lib/haptics';
import { SPARKLE_PATH } from '@/ui/brand-mark';
import { Card } from '@/ui/card';
import { Text } from '@/ui/text';

/**
 * The reward layer: glow, sparkles and the counting amount. The log is quiet so that these can be
 * loud, and they belong to rewards and to nothing else. At most one thing glows per screen.
 *
 * Timing, from the design system: the ready halo breathes over 2.4s, sparkles twinkle for 600ms,
 * the amount counts up over 800ms, and an earned moment is over in 1.8s. With the device's
 * reduce-motion setting on, nothing moves: the halo, the sparkles and the final amount stand still.
 */
export const EARNED_MOMENT_MS = 1800;
const BREATHE_MS = 2400;
const TWINKLE_MS = 600;
const COUNT_UP_MS = 800;

export type GlowLevel = 'ready' | 'earned';

type Glow = { offsetY: number; blur: number; opacity: number };

/** The design system's glow-ready and glow-earned shadows, as geometry plus strength, per theme. */
const GLOW: Record<'light' | 'dark', Record<GlowLevel, Glow>> = {
  light: {
    ready: { offsetY: 2, blur: 14, opacity: 0.24 },
    earned: { offsetY: 4, blur: 28, opacity: 0.4 },
  },
  dark: {
    ready: { offsetY: 0, blur: 20, opacity: 0.42 },
    earned: { offsetY: 0, blur: 34, opacity: 0.7 },
  },
};

type HaloProps = {
  level: GlowLevel;
  /** Swells slowly between ready and earned strength: a reward waiting to be claimed. */
  breathing?: boolean;
  /** The corner radius of what the halo surrounds. A card is 16. */
  radius?: number;
};

/**
 * The glow around something that is yours to take or was just earned. Place it first inside a
 * `relative` wrapper around the card: it fills the wrapper and shines out from its edge.
 */
function Halo({ level, breathing = false, radius = 16 }: HaloProps) {
  const { theme } = useUniwind();
  const xp = useCSSVariable('--color-xp');
  const reduceMotion = useReducedMotion();
  const glow = GLOW[theme === 'dark' ? 'dark' : 'light'];
  const rest = glow[level];
  const from = glow.ready.opacity;
  const to = glow.earned.opacity;
  const strength = useSharedValue(rest.opacity);

  useEffect(() => {
    if (breathing && !reduceMotion) {
      const half = { duration: BREATHE_MS / 2, easing: Easing.inOut(Easing.ease) };
      strength.set(from);
      strength.set(withRepeat(withSequence(withTiming(to, half), withTiming(from, half)), -1));
    } else {
      strength.set(rest.opacity);
    }
    return () => cancelAnimation(strength);
  }, [breathing, from, reduceMotion, rest.opacity, strength, to]);

  const animated = useAnimatedStyle(() => ({ opacity: strength.get() }));
  const colour = typeof xp === 'string' ? xp : 'transparent';
  // The shadow is drawn at full strength in `xp`; the layer's opacity is what makes it a glow.
  const shadow = Platform.select<ViewStyle>({
    web: { boxShadow: `0px ${rest.offsetY}px ${rest.blur}px ${colour}` },
    default: {
      boxShadow: [
        {
          offsetX: 0,
          offsetY: rest.offsetY,
          blurRadius: rest.blur,
          spreadDistance: 0,
          color: colour,
        },
      ],
    },
  });

  return (
    <Animated.View
      style={[
        StyleSheet.absoluteFill,
        { borderRadius: radius, pointerEvents: 'none' },
        shadow,
        animated,
      ]}
    />
  );
}

export type Spark = {
  /** Where its top-left corner sits in the `relative` box around it. */
  left: number;
  top: number;
  /** 16px, or 10px when small. */
  small?: boolean;
  /** How long after the others it starts to twinkle, in milliseconds. */
  delay?: number;
};

type SparklesProps = {
  sparks: Spark[];
  /** After twinkling, sparkles fade away. Set this to leave them shining, as on the level-up screen. */
  stay?: boolean;
};

/**
 * Four-point stars around an amount. They are decoration: the amount and the words carry the
 * meaning, so a screen reader is not told about them.
 */
function Sparkles({ sparks, stay = false }: SparklesProps) {
  return (
    <View
      className="pointer-events-none absolute inset-0"
      accessibilityElementsHidden
      importantForAccessibility="no-hide-descendants">
      {sparks.map((spark, index) => (
        <Sparkle key={index} spark={spark} stay={stay} />
      ))}
    </View>
  );
}

function Sparkle({ spark, stay }: { spark: Spark; stay: boolean }) {
  const colour = useCSSVariable('--color-xp-bright');
  const reduceMotion = useReducedMotion();
  const shine = useSharedValue(reduceMotion ? 1 : 0);
  const delay = spark.delay ?? 0;

  useEffect(() => {
    if (reduceMotion) {
      shine.set(1);
      return;
    }
    const half = { duration: TWINKLE_MS / 2, easing: Easing.inOut(Easing.ease) };
    shine.set(
      withDelay(
        delay,
        withSequence(
          withTiming(1, half),
          withTiming(0.35, half),
          withTiming(stay ? 1 : 0, { duration: TWINKLE_MS / 2 })
        )
      )
    );
    return () => cancelAnimation(shine);
  }, [delay, reduceMotion, shine, stay]);

  const animated = useAnimatedStyle(() => {
    const value = shine.get();
    return { opacity: value, transform: [{ scale: 0.7 + 0.3 * value }] };
  });
  const size = spark.small ? 10 : 16;

  // The class keeps the xp-bright token in the stylesheet; the star itself takes it as a fill.
  return (
    <Animated.View
      className="absolute text-xp-bright"
      style={[{ left: spark.left, top: spark.top }, animated]}>
      <Svg width={size} height={size} viewBox="0 0 16 16">
        <Path d={SPARKLE_PATH} fill={typeof colour === 'string' ? colour : undefined} />
      </Svg>
    </Animated.View>
  );
}

/** Counts from zero to `target` once, when first shown. Jumps straight there with reduce motion on. */
function useCountUp(target: number): number {
  const reduceMotion = useReducedMotion();
  const [value, setValue] = useState(reduceMotion ? target : 0);

  useEffect(() => {
    if (reduceMotion) {
      return;
    }
    const startedAt = Date.now();
    let frame = requestAnimationFrame(function tick() {
      const elapsed = Date.now() - startedAt;
      setValue(countUpValue(target, elapsed, COUNT_UP_MS));
      if (elapsed < COUNT_UP_MS) {
        frame = requestAnimationFrame(tick);
      }
    });
    return () => cancelAnimationFrame(frame);
  }, [reduceMotion, target]);

  return reduceMotion ? target : value;
}

/** Where the sparkles sit around an amount set in `reward`. */
const AMOUNT_SPARKS: Spark[] = [
  { left: 6, top: 0 },
  { left: 30, top: 24, small: true, delay: 150 },
  { left: -6, top: 30, small: true, delay: 300 },
  { left: 52, top: 10, delay: 450 },
];

/** An XP amount at the moment it is earned: counting up in `reward`, with sparkles beside it. */
function RewardAmount({ xp }: { xp: number }) {
  const shown = useCountUp(xp);
  return (
    <View className="flex-row items-center py-2">
      <Text variant="reward" accessibilityLabel={formatXpAmount(xp)}>
        {formatXpAmount(shown)}
      </Text>
      <View className="relative ml-2 h-10 w-16">
        <Sparkles sparks={AMOUNT_SPARKS} />
      </View>
    </View>
  );
}

type RewardEarnedProps = {
  /** What was earned, in a few words: `Quest complete`, `Tier 3 unlocked`, `Workout complete`. */
  label: string;
  xp: number;
  /** What sits under the amount: the level bar after the payout, or a line of detail. */
  children?: React.ReactNode;
};

/**
 * The moment a reward is paid: a claimed quest, a finished workout, a new badge tier. Show it in
 * place of the card it belongs to for `EARNED_MOMENT_MS`, then go back to the resting card. Never
 * for held XP: a held workout shows the neutral `XP held` chip and no moment at all.
 */
function RewardEarned({ label, xp, children }: RewardEarnedProps) {
  useEffect(() => {
    successHaptic();
  }, []);

  return (
    <View className="relative">
      <Halo level="earned" />
      <Card className="border-xp">
        <View>
          <Text variant="label">{label}</Text>
          <RewardAmount xp={xp} />
        </View>
        {children}
      </Card>
    </View>
  );
}

/**
 * Whether the earned moment is playing: true for `EARNED_MOMENT_MS` after `earned` turns true while
 * the component is on screen. Something that was already earned when it appeared does not replay,
 * unless `owed` says that its moment has never played: then it plays as the component appears.
 */
function useEarnedMoment(earned: boolean, owed: boolean = false): boolean {
  const [seen, setSeen] = useState(owed ? false : earned);
  const [playing, setPlaying] = useState(false);
  if (seen !== earned) {
    setSeen(earned);
    setPlaying(earned);
  }

  useEffect(() => {
    if (!playing) {
      return;
    }
    const timer = setTimeout(() => setPlaying(false), EARNED_MOMENT_MS);
    return () => clearTimeout(timer);
  }, [playing]);

  return playing;
}

export { Halo, RewardAmount, RewardEarned, Sparkles, useEarnedMoment };
