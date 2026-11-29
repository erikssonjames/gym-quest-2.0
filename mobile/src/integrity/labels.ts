import { formatXp } from '@/lib/format';

import type { WorkoutCheck } from './api';

/**
 * What a player is told about how a session was counted, one sentence each: where its XP stands
 * with the review, what the backend noted, and what the day's limit took off. Empty for a session
 * there is nothing to say about, which is most of them.
 *
 * @param check what the backend noted, if it has looked at the workout
 * @param dailyLimitXp what the limit on a day's workouts took off this one, if anything
 */
export function describeCounting(
  check: WorkoutCheck | null | undefined,
  dailyLimitXp: number | undefined
): string[] {
  const lines: string[] = [];
  if (check?.status === 'HELD') {
    lines.push('The XP of this session is held until someone has reviewed it.');
  } else if (check?.status === 'APPROVED') {
    lines.push('This session was reviewed, and its XP was paid.');
  } else if (check?.status === 'REJECTED') {
    lines.push('This session was reviewed and not accepted. It earns no XP.');
  } else if (check?.status === 'REVOKED') {
    lines.push('A reviewer took back the XP of this session. Your account standing says why.');
  }
  lines.push(...(check?.notes ?? []).map((note) => note.message));
  if (dailyLimitXp) {
    lines.push(
      `Sessions of one day pay less after the first few thousand XP. That took ${formatXp(dailyLimitXp)} off this one.`
    );
  }
  return lines;
}
