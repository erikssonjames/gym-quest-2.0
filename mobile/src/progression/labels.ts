import { formatNumber, joinMeta } from '@/lib/format';
import type { IconName } from '@/ui/app-icon';

import type { WorkoutXp } from './api';

/**
 * How the game's skills read in the app. Skills are data on the backend, so a skill this build has
 * never seen still gets a readable name and an icon.
 */
const SKILLS: Record<string, { label: string; icon: IconName }> = {
  PUSH: { label: 'Push', icon: 'skillPush' },
  PULL: { label: 'Pull', icon: 'skillPull' },
  LEGS: { label: 'Legs', icon: 'skillLegs' },
  CORE: { label: 'Core', icon: 'skillCore' },
};

export function skillOf(skill: string): { label: string; icon: IconName } {
  const words = skill.toLowerCase().replace(/_/g, ' ');
  return SKILLS[skill] ?? { label: words.charAt(0).toUpperCase() + words.slice(1), icon: 'xp' };
}

/** What a workout paid in each skill, on one line: `Push 300 · Pull 150`. */
export function describeSkillXp(paid: WorkoutXp): string {
  return joinMeta(
    ...paid.skills.map((entry) => `${skillOf(entry.skill).label} ${formatNumber(entry.xp)}`)
  );
}
