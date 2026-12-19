import * as Haptics from 'expo-haptics';
import { Platform } from 'react-native';

/** The light tap that goes with ticking a set, for a thumb that covers the tick. */
export function tickHaptic(): void {
  if (Platform.OS === 'web') {
    return;
  }
  Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light).catch(() => undefined);
}

/**
 * The tap that goes with a reward being paid. A phone without a haptic engine, or with haptics
 * turned off, stays silent; nothing depends on it.
 */
export function successHaptic(): void {
  if (Platform.OS === 'web') {
    return;
  }
  Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success).catch(() => undefined);
}
