import type { PlanChange, Problem } from './store';
import type { WorkoutPlan } from './workout';

/** A planned workout as the app lists it: the backend's, or one this phone has still to send. */
export type ListedPlan = WorkoutPlan & {
  /** Saved on this phone, not yet on the backend. */
  waiting?: boolean;
  /** Why the backend refused the last change to it. The plan is shown as the player left it. */
  problem?: Problem;
};

export function byName(a: WorkoutPlan, b: WorkoutPlan): number {
  return a.name.localeCompare(b.name, undefined, { sensitivity: 'base' }) || a.id.localeCompare(b.id);
}

/**
 * The plans the backend has, with the changes this phone has still to send laid over them: a plan
 * that waits to be saved is listed as the player left it, and one that waits to be deleted is gone
 * already. So a plan made without a connection can be opened, and started, at once.
 */
export function withPlanChanges(plans: WorkoutPlan[], changes: PlanChange[]): ListedPlan[] {
  const listed = new Map<string, ListedPlan>(plans.map((plan) => [plan.id, plan]));
  for (const change of changes) {
    if (change.plan) {
      listed.set(change.id, { ...change.plan, waiting: true, problem: change.problem });
    } else {
      listed.delete(change.id);
    }
  }
  return [...listed.values()].sort(byName);
}
