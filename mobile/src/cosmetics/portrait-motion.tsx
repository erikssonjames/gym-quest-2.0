import { useLowPowerMode } from 'expo-battery';
import { useIsFocused } from 'expo-router';
import { useEffect, useId, useState } from 'react';
import { AccessibilityInfo, AppState, StyleSheet } from 'react-native';
import Animated, {
  cancelAnimation,
  Easing,
  interpolate,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withRepeat,
  withTiming,
  type SharedValue,
} from 'react-native-reanimated';
import Svg, {
  Circle,
  Defs,
  Ellipse,
  LinearGradient,
  Path,
  RadialGradient,
  Rect,
  Stop,
} from 'react-native-svg';

import type { Effect } from './portrait-effects';

type Props = { effect: Effect; size: number };

// Only mounted for full portraits. Lists, photos and the static gallery grid never subscribe.
export function PortraitMotion(props: Props) {
  const focused = useIsFocused();
  const lowPower = useLowPowerMode();
  const initial = useReducedMotion();
  const [reduced, setReduced] = useState(initial);
  const [active, setActive] = useState(AppState.currentState === 'active');
  useEffect(() => {
    const app = AppState.addEventListener('change', (state) => setActive(state === 'active'));
    const motion = AccessibilityInfo.addEventListener('reduceMotionChanged', setReduced);
    return () => {
      app.remove();
      motion.remove();
    };
  }, []);
  return focused && active && !lowPower && !reduced ? <Atmosphere {...props} /> : null;
}

function Atmosphere({ effect, size }: Props) {
  const { signature, color, eyes, trace } = effect;
  const id = 'light' + useId().replace(/[^a-zA-Z0-9]/g, '');
  const clock = useSharedValue(0);
  useEffect(() => {
    // All layers share a clock on the UI thread. Each appearance has a slightly different tempo.
    clock.set(
      withRepeat(withTiming(1, { duration: 8200 + Math.random() * 3200, easing: Easing.linear }), -1)
    );
    return () => cancelAnimation(clock);
  }, [clock]);

  const pulse = useAnimatedStyle(() => {
    const angle = clock.get() * 2 * Math.PI;
    const shimmer = signature === 'flicker' ? 0.1 * Math.sin(angle * 19) + 0.08 * Math.cos(angle * 11) : 0;
    return { opacity: 0.52 + 0.22 * Math.sin(angle * 3) + shimmer };
  });
  const accent = useAnimatedStyle(() => {
    const t = clock.get();
    // A single short discharge along the painted branches, never a full-screen flash.
    if (signature === 'bolt') {
      return { opacity: interpolate(t, [0, 0.19, 0.206, 0.23, 0.295, 1], [0.06, 0.06, 1, 0.52, 0.06, 0.06]) };
    }
    const flicker = signature === 'flicker' ? 0.09 * Math.sin(t * Math.PI * 28) : 0;
    return { opacity: interpolate(t, [0, 0.12, 0.21, 0.35, 1], [0.14, 0.14, 0.87, 0.14, 0.14]) + flicker };
  });
  const sweep = useAnimatedStyle(() => {
    const t = clock.get();
    if (signature === 'scan') {
      return {
        opacity: interpolate(t, [0, 0.09, 0.18, 0.26, 0.34, 1], [0, 0, 0.48, 0.48, 0, 0]),
        transform: [
          { translateX: interpolate(t, [0.09, 0.34], [-size, size], 'clamp') },
          { skewX: '-22deg' },
        ],
      };
    }
    return { opacity: 0.32, transform: [{ rotate: `${t * (signature === 'rays' ? 30 : 360)}deg` }] };
  });

  return (
    <>
      <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, pulse]}>
        <Svg width={size} height={size} viewBox="0 0 200 200">
          <Defs>
            <RadialGradient id={id} cx="50%" cy="50%" r="50%">
              <Stop offset="0" stopColor="#ffffff" />
              <Stop offset="0.22" stopColor={color} stopOpacity={0.96} />
              <Stop offset="1" stopColor={color} stopOpacity={0} />
            </RadialGradient>
          </Defs>
          {eyes.map(([x, y]) => (
            <Ellipse key={x} cx={x} cy={y} rx={14} ry={8} fill={`url(#${id})`} />
          ))}
          <Circle cx={100} cy={100} r={98} stroke={color} strokeWidth={3} fill="none" opacity={0.55} />
        </Svg>
      </Animated.View>
      <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, accent]}>
        <Svg width={size} height={size} viewBox="0 0 200 200">
          {[8, 4, 1.4].map((width, index) => (
            <Path
              key={width}
              d={trace}
              stroke={index === 2 ? '#fff' : color}
              strokeWidth={width}
              strokeLinejoin="round"
              strokeLinecap="round"
              fill="none"
              opacity={[0.17, 0.56, 1][index]}
            />
          ))}
        </Svg>
      </Animated.View>
      {(signature === 'scan' || signature === 'rays' || signature === 'orbit') && (
        <Animated.View pointerEvents="none" style={[StyleSheet.absoluteFill, sweep]}>
          <Svg width={size} height={size} viewBox="0 0 200 200">
            {signature === 'scan' ? (
              <>
                <Defs>
                  <LinearGradient id={id + 'scan'} x1="0%" x2="100%" y1="0%" y2="0%">
                    <Stop offset="0" stopColor={color} stopOpacity={0} />
                    <Stop offset="0.55" stopColor="#ffffff" />
                    <Stop offset="1" stopColor={color} stopOpacity={0} />
                  </LinearGradient>
                </Defs>
                <Rect x={84} width={32} height={200} fill={`url(#${id}scan)`} />
              </>
            ) : signature === 'rays' ? (
              Array.from({ length: 12 }, (_, i) => (
                <Path key={i} d="M96 0H104L100 44Z" fill={color} transform={`rotate(${i * 30} 100 100)`} />
              ))
            ) : (
              <Path
                d="M20 100A80 80 0 0 1 100 20 M180 100A80 80 0 0 1 100 180"
                stroke={color}
                strokeWidth={1.6}
                fill="none"
              />
            )}
          </Svg>
        </Animated.View>
      )}
      {Array.from({ length: size >= 120 ? 8 : 4 }, (_, index) => (
        <Particle key={index} index={index} clock={clock} effect={effect} size={size} />
      ))}
    </>
  );
}

function Particle({ index, effect, size, clock }: Props & { index: number; clock: SharedValue<number> }) {
  const { mote, color } = effect;
  const falling = mote === 'snow' || mote === 'leaf' || mote === 'petal' || mote === 'rain';
  const wind = mote === 'rain' ? -0.22 : falling ? 0.14 : -0.04;
  const scale = mote === 'mist' ? 0.44 : mote === 'rain' ? 0.13 : 0.045 + (index % 3) * 0.014;
  const side = size * scale;
  const speed = mote === 'rain' ? 9 : mote === 'mist' ? 2 : 2 + (index % 3);
  const motion = useAnimatedStyle(() => {
    const t = (clock.get() * speed + index * 0.38197) % 1;
    const drift = Math.sin(t * 6.28 + index) * (mote === 'rain' ? 0 : 0.055);
    // Keep the central face clear, with particles following the edges of the circle.
    const lane = 0.13 + (index % 4) * 0.068;
    const x = (index % 2 ? lane : 1 - lane) + drift + wind * (t - 0.5);
    const y = falling ? t : 1 - t;
    return {
      opacity: Math.sin(t * Math.PI) * (mote === 'mist' ? 0.28 : 0.92),
      transform: [
        { translateX: x * size - side / 2 },
        { translateY: y * size - side / 2 },
        { rotate: `${mote === 'rain' || mote === 'mist' ? 0 : t * 240}deg` },
      ],
    };
  });
  return (
    <Animated.View
      pointerEvents="none"
      style={[{ position: 'absolute', top: 0, left: 0, width: side, height: side }, motion]}>
      <Svg width={side} height={side} viewBox="0 0 20 20">
        {mote === 'bubble' ? (
          <Circle cx={10} cy={10} r={7} stroke={color} fill="none" strokeWidth={2} />
        ) : mote === 'mist' ? (
          <Path d="M0 16Q4 6 11 10T20 2Q19 15 11 12T0 16" fill={color} />
        ) : mote === 'rain' ? (
          <Path d="M13 0L9 20" stroke={color} strokeWidth={0.9} />
        ) : mote === 'petal' || mote === 'leaf' ? (
          <Path d="M2 17Q1 3 17 2Q19 17 2 17" fill={mote === 'petal' ? '#ff4554' : color} />
        ) : mote === 'stone' ? (
          <Path d="M4 13L6 4L13 3L17 11L10 16Z" fill="#554433" stroke={color} />
        ) : mote === 'ember' ? (
          <Path d="M10 1Q19 14 10 18Q3 16 10 1" fill="#ffe591" stroke={color} strokeWidth={2} />
        ) : (
          <Path d="M10 0L12 8L20 10L12 12L10 20L8 12L0 10L8 8Z" fill="white" stroke={color} />
        )}
      </Svg>
    </Animated.View>
  );
}
