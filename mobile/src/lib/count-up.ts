/**
 * How far a count from zero to `target` has come after `elapsed` of `duration`: fast at first,
 * then settling. Used for an XP amount at the moment it is earned.
 */
export function countUpValue(target: number, elapsed: number, duration: number): number {
  if (duration <= 0 || elapsed >= duration) {
    return target;
  }
  const progress = Math.max(0, elapsed) / duration;
  return Math.round(target * (1 - (1 - progress) ** 3));
}
