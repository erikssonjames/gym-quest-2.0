import { useIsFocused } from 'expo-router';
import { useEffect, useState } from 'react';
import { AccessibilityInfo, AppState } from 'react-native';
import {
  cancelAnimation,
  Easing,
  useReducedMotion,
  useSharedValue,
  withRepeat,
  withTiming,
} from 'react-native-reanimated';

import { useLowPowerMode } from './low-power';

export function useCosmeticMotion() {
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
  return focused && active && !lowPower && !reduced;
}

export function useSceneClock() {
  const clock = useSharedValue(0);
  useEffect(() => {
    // All layers share a clock on the UI thread. Each appearance has a slightly different tempo.
    clock.set(
      withRepeat(withTiming(1, { duration: 8200 + Math.random() * 3200, easing: Easing.linear }), -1)
    );
    return () => cancelAnimation(clock);
  }, [clock]);

  return clock;
}
