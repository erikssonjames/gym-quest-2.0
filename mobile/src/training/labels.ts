import type { IconName } from '@/ui/app-icon';

import type { Exercise, ExerciseKind } from './workout';

/**
 * How the catalog's values read in the app. The catalog is data and can grow without an app
 * release, so a value this build has never seen still gets a readable name.
 */

/** The order the catalog is browsed in. Groups this build does not know come after these. */
export const MUSCLE_GROUPS = ['CHEST', 'BACK', 'SHOULDERS', 'ARMS', 'LEGS', 'CORE', 'FULL_BODY'];

const EQUIPMENT: Record<string, string> = {
  NONE: 'No equipment',
};

const KIND: Record<ExerciseKind, { icon: IconName; label: string }> = {
  WEIGHTS: { icon: 'exerciseWeights', label: 'Weight and reps' },
  BODYWEIGHT: { icon: 'exerciseBodyweight', label: 'Reps' },
  HOLD: { icon: 'exerciseHold', label: 'Timed hold' },
};

/** `FULL_BODY` → `Full body`. */
function readable(value: string): string {
  const words = value.toLowerCase().replace(/_/g, ' ');
  return words.charAt(0).toUpperCase() + words.slice(1);
}

export function muscleGroupLabel(group: string): string {
  return readable(group);
}

export function equipmentLabel(equipment: string): string {
  return EQUIPMENT[equipment] ?? readable(equipment);
}

/** The icon and the words for what one set of an exercise records. */
export function kindOf(exercise: Pick<Exercise, 'kind'> | undefined): { icon: IconName; label: string } {
  return (exercise && KIND[exercise.kind]) ?? KIND.WEIGHTS;
}
