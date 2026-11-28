import * as Haptics from 'expo-haptics';
import { Platform } from 'react-native';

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
