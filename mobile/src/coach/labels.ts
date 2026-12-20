import { formatCount, formatFullDate } from '@/lib/format';

import type { CoachState, Goal, WorkoutDraft, WorkoutRequest } from './api';

export type Equipment = NonNullable<WorkoutRequest['equipment']>[number];

export const GOALS: { value: Goal; label: string }[] = [
  { value: 'GENERAL', label: 'General fitness' },
  { value: 'STRENGTH', label: 'Strength' },
  { value: 'MUSCLE', label: 'Muscle' },
  { value: 'ENDURANCE', label: 'Endurance' },
];

/** What can be chosen to train with. Choosing nothing is everything. */
export const EQUIPMENT: Equipment[] = ['BARBELL', 'DUMBBELL', 'KETTLEBELL', 'MACHINE', 'CABLE', 'NONE'];

/** What is chosen after a press: a choice goes on or off, and no equipment goes with no other. */
export function pressEquipment(chosen: Equipment[], pressed: Equipment): Equipment[] {
  if (chosen.includes(pressed)) {
    return chosen.filter((other) => other !== pressed);
  }
  return pressed === 'NONE' ? ['NONE'] : [...chosen.filter((other) => other !== 'NONE'), pressed];
}

/** How long a workout can be asked to take. The backend allows more than is offered. */
export const MINUTES = { min: 15, max: 120, step: 5 } as const;

/** How many workouts the player can still have built, as a line under the title. */
export function triesLine(state: Pick<CoachState, 'member' | 'triesLeft' | 'nextTryAt'>): string {
  if (state.member) {
    return state.triesLeft > 0
      ? `${formatCount(state.triesLeft, 'workout')} left in these 30 days`
      : `None left. The next one is on ${formatFullDate(state.nextTryAt ?? new Date().toISOString())}`;
  }
  return state.triesLeft > 0
    ? `${state.triesLeft === 1 ? '1 free try' : `${state.triesLeft} free tries`} left`
    : 'Your free tries are used';
}

/** What to say about a draft that came to nothing. */
export function problemOf(draft: Pick<WorkoutDraft, 'problem'>): { title: string; line: string } {
  return draft.problem === 'DECLINED'
    ? {
        title: 'The AI made no workout of that',
        line: 'Ask in another way. It only builds workouts, and gives no advice on pain, injuries or diet. This cost no try.',
      }
    : {
        title: 'The AI did not answer',
        line: 'Try again in a moment. This cost no try.',
      };
}
