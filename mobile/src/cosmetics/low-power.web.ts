/**
 * A browser does not tell whether the device saves power. `expo-battery` is not asked, because its hook
 * crashes there: it listens for changes, which the web version of the package cannot do (58.0.4).
 */
export function useLowPowerMode(): boolean {
  return false;
}
