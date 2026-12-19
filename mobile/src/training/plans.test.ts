import { withPlanChanges } from './plans';
import type { WorkoutPlan } from './workout';

function plan(id: string, name: string): WorkoutPlan {
  return { id, name, updatedAt: '2026-12-01T10:00:00Z', exercises: [{ exerciseId: 'bench', targetSets: 3, targetReps: 10 }] };
}

describe('withPlanChanges', () => {
  const push = plan('a', 'Push day');
  const pull = plan('b', 'Pull day');

  it('lists what the backend has when nothing waits', () => {
    expect(withPlanChanges([push, pull], [])).toEqual([pull, push]);
  });

  it('lists a plan that waits to be saved as the player left it', () => {
    const renamed = plan('a', 'Chest day');
    const made = plan('c', 'Leg day');

    const listed = withPlanChanges([push, pull], [
      { id: 'a', plan: renamed },
      { id: 'c', plan: made },
    ]);

    expect(listed.map((one) => [one.name, one.waiting ?? false])).toEqual([
      ['Chest day', true],
      ['Leg day', true],
      ['Pull day', false],
    ]);
  });

  it('leaves out a plan that waits to be deleted', () => {
    expect(withPlanChanges([push, pull], [{ id: 'a', plan: null }])).toEqual([pull]);
  });

  it('keeps a refused change in the list, with the reason', () => {
    const problem = { message: 'A workout can have 30 exercises at most.', requestId: 'req-1' };

    const [listed] = withPlanChanges([], [{ id: 'a', plan: push, problem }]);

    expect(listed.problem).toEqual(problem);
    expect(listed.name).toBe('Push day');
  });
});
