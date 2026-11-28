import {
  beginWorkout,
  describeSet,
  describeTarget,
  groupByExercise,
  parseNumber,
  readSetValues,
  summarise,
  toRequest,
  validateReps,
  validateSeconds,
  validateWeight,
  volumeKg,
  withExercise,
  withoutExercise,
  withoutSet,
  withSet,
  type WorkoutPlan,
  type WorkoutSet,
} from './workout';

const BENCH = 'bench';
const PLANK = 'plank';
const START = new Date('2026-11-28T17:00:00Z');

const set = (id: string, exerciseId: string, values: Partial<WorkoutSet>): WorkoutSet => ({
  id,
  exerciseId,
  performedAt: START.toISOString(),
  ...values,
});

const plan: WorkoutPlan = {
  id: 'plan-1',
  name: 'Push day',
  updatedAt: START.toISOString(),
  exercises: [
    { exerciseId: BENCH, targetSets: 3, targetReps: 8 },
    { exerciseId: PLANK, targetSets: 2, targetSeconds: 60 },
    { exerciseId: BENCH, targetSets: 1, targetReps: 20 },
  ],
};

describe('a workout on the phone', () => {
  it('starts empty for a freestyle session', () => {
    expect(beginWorkout('w1', START)).toEqual({
      id: 'w1',
      startedAt: '2026-11-28T17:00:00.000Z',
      exercises: [],
      sets: [],
    });
  });

  it('takes its name and its exercises from a plan, each exercise once', () => {
    const workout = beginWorkout('w1', START, plan);

    expect(workout.planId).toBe('plan-1');
    expect(workout.name).toBe('Push day');
    expect(workout.exercises).toEqual([
      { exerciseId: BENCH, targetSets: 3, targetReps: 8, targetSeconds: undefined },
      { exerciseId: PLANK, targetSets: 2, targetReps: undefined, targetSeconds: 60 },
    ]);
  });

  it('adds an exercise once, and a set brings its exercise along', () => {
    const empty = beginWorkout('w1', START);
    const withBench = withExercise(empty, BENCH);

    expect(withExercise(withBench, BENCH)).toBe(withBench);
    const logged = withSet(empty, set('s1', PLANK, { durationSeconds: 45 }));
    expect(logged.exercises).toEqual([{ exerciseId: PLANK }]);
    expect(logged.sets).toHaveLength(1);
  });

  it('only lets go of an exercise that has no sets', () => {
    const logged = withSet(withExercise(beginWorkout('w1', START), PLANK), set('s1', BENCH, { reps: 5, weightKg: 60 }));

    expect(withoutExercise(logged, BENCH)).toBe(logged);
    expect(withoutExercise(logged, PLANK).exercises).toEqual([{ exerciseId: BENCH }]);
    expect(withoutExercise(withoutSet(logged, 's1'), BENCH).exercises).toEqual([{ exerciseId: PLANK }]);
  });

  it('sends the backend the workout without what only the phone needs', () => {
    const workout = {
      ...withSet(beginWorkout('w1', START, plan), set('s1', BENCH, { reps: 8, weightKg: 60 })),
      finishedAt: '2026-11-28T18:00:00.000Z',
      problem: { message: 'refused' },
    };

    expect(toRequest(workout)).toEqual({
      planId: 'plan-1',
      name: 'Push day',
      startedAt: '2026-11-28T17:00:00.000Z',
      finishedAt: '2026-11-28T18:00:00.000Z',
      sets: workout.sets,
    });
  });
});

describe('totals', () => {
  const sets = [
    set('s1', BENCH, { reps: 10, weightKg: 60 }),
    set('s2', PLANK, { durationSeconds: 45 }),
    set('s3', BENCH, { reps: 8, weightKg: 62.5 }),
    set('s4', 'pull-up', { reps: 6 }),
  ];

  it('counts volume as weight times reps', () => {
    expect(volumeKg(sets)).toBe(1100);
  });

  it('groups sets under their exercises in the order they were first done', () => {
    expect(groupByExercise(sets).map((group) => [group.exerciseId, group.sets.length])).toEqual([
      [BENCH, 2],
      [PLANK, 1],
      ['pull-up', 1],
    ]);
  });

  it('summarises a finished workout like the backend does', () => {
    const workout = { ...beginWorkout('w1', START), sets, finishedAt: '2026-11-28T18:00:00.000Z' };

    expect(summarise(workout)).toEqual({
      id: 'w1',
      name: undefined,
      startedAt: '2026-11-28T17:00:00.000Z',
      finishedAt: '2026-11-28T18:00:00.000Z',
      setCount: 4,
      volumeKg: 1100,
    });
  });
});

describe('words', () => {
  it('describes a set by what it records', () => {
    expect(describeSet({ reps: 10, weightKg: 62.5 }, 'WEIGHTS')).toBe('62.5 kg × 10');
    expect(describeSet({ reps: 10 }, 'BODYWEIGHT')).toBe('10 reps');
    expect(describeSet({ reps: 1, weightKg: 5 }, 'BODYWEIGHT')).toBe('1 rep · +5 kg');
    expect(describeSet({ durationSeconds: 90 }, 'HOLD')).toBe('1 min 30 s');
    expect(describeSet({ durationSeconds: 45, weightKg: 10 }, 'HOLD')).toBe('45 s · +10 kg');
  });

  it('describes a target, and says nothing when there is none', () => {
    expect(describeTarget({ targetSets: 3, targetReps: 8 })).toBe('3 sets × 8 reps');
    expect(describeTarget({ targetSets: 2, targetSeconds: 60 })).toBe('2 sets × 1 min');
    expect(describeTarget({ targetSets: 1 })).toBe('1 set');
    expect(describeTarget({})).toBeUndefined();
  });
});

describe('what is typed into a set', () => {
  it('reads numbers with a point or a comma', () => {
    expect(parseNumber('62.5')).toBe(62.5);
    expect(parseNumber(' 62,5 ')).toBe(62.5);
    expect(parseNumber('')).toBeUndefined();
    expect(parseNumber('-5')).toBeUndefined();
    expect(parseNumber('ten')).toBeUndefined();
  });

  it('checks each field', () => {
    expect(validateWeight('', true)).toBe('Enter a weight');
    expect(validateWeight('', false)).toBeUndefined();
    expect(validateWeight('62,5', true)).toBeUndefined();
    expect(validateWeight('62.555', true)).toBe('Use at most two decimals');
    expect(validateWeight('5000', true)).toBe('Enter a weight up to 1,000 kg');
    expect(validateReps('10')).toBeUndefined();
    expect(validateReps('0')).toBe('Enter the reps');
    expect(validateReps('2.5')).toBe('Enter the reps');
    expect(validateReps('5000')).toBe('Enter up to 1,000 reps');
    expect(validateSeconds('45')).toBeUndefined();
    expect(validateSeconds('')).toBe('Enter the seconds');

    // An exercise has bounds of its own, and a set beyond them is not logged.
    const bench = { maxWeightKg: 450, maxReps: 200 };
    expect(validateWeight('450', true, bench)).toBeUndefined();
    expect(validateWeight('450.5', true, bench)).toBe('Enter a weight up to 450 kg');
    expect(validateReps('200', bench)).toBeUndefined();
    expect(validateReps('201', bench)).toBe('Enter up to 200 reps');
    const plank = { maxWeightKg: 250, maxSeconds: 14_400 };
    expect(validateSeconds('14400', plank)).toBeUndefined();
    expect(validateSeconds('14401', plank)).toBe('Enter up to 14,400 seconds');
    expect(validateWeight('251', false, plank)).toBe('Enter a weight up to 250 kg');
  });

  it('keeps the values that belong to the kind of exercise', () => {
    const typed = { weight: '60', reps: '10', seconds: '45' };

    expect(readSetValues('WEIGHTS', typed)).toEqual({ reps: 10, weightKg: 60 });
    expect(readSetValues('BODYWEIGHT', typed)).toEqual({ reps: 10, weightKg: 60 });
    expect(readSetValues('BODYWEIGHT', { ...typed, weight: '' })).toEqual({ reps: 10 });
    expect(readSetValues('HOLD', { ...typed, weight: '0' })).toEqual({ durationSeconds: 45 });
  });
});
