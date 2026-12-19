import {
  beginWorkout,
  bestSet,
  checkRow,
  describeGain,
  describeSet,
  describeSets,
  describeTarget,
  describeTargetShort,
  groupByExercise,
  parseNumber,
  readSetValues,
  rowsLeft,
  rowsOf,
  summarise,
  tickedAtOnce,
  toRequest,
  validateReps,
  validateSeconds,
  validateWeight,
  volumeKg,
  withExercise,
  withoutExercise,
  withoutLastRow,
  withoutSet,
  withoutTyped,
  withRow,
  withRowsAdded,
  withSet,
  withTyped,
  type LocalWorkout,
  type SetValues,
  type WorkoutPlan,
  type WorkoutSet,
} from './workout';

jest.mock('expo-crypto', () => ({
  getRandomBytes: (count: number) =>
    new Uint8Array(jest.requireActual('node:crypto').randomBytes(count)),
}));

const BENCH = 'bench';
const PLANK = 'plank';
const START = new Date('2026-11-28T17:00:00Z');

const anyRow = { id: expect.any(String) };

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
      { exerciseId: BENCH, targetSets: 3, targetReps: 8, rows: [anyRow, anyRow, anyRow] },
      { exerciseId: PLANK, targetSets: 2, targetSeconds: 60, rows: [anyRow, anyRow] },
    ]);
    expect(rowsLeft(workout)).toBe(5);
  });

  it('adds an exercise once, and a set brings its exercise along', () => {
    const empty = beginWorkout('w1', START);
    const withBench = withExercise(empty, BENCH);

    expect(withExercise(withBench, BENCH)).toBe(withBench);
    const logged = withSet(empty, set('s1', PLANK, { durationSeconds: 45 }));
    expect(logged.exercises).toEqual([{ exerciseId: PLANK, rows: [{ id: 's1' }] }]);
    expect(logged.sets).toHaveLength(1);
  });

  it('lets go of an exercise with the sets that were logged of it', () => {
    const logged = withSet(withExercise(beginWorkout('w1', START), PLANK), set('s1', BENCH, { reps: 5, weightKg: 60 }));

    const without = withoutExercise(logged, BENCH);
    expect(without.exercises.map((exercise) => exercise.exerciseId)).toEqual([PLANK]);
    expect(without.sets).toEqual([]);
    expect(withoutExercise(logged, PLANK).sets).toHaveLength(1);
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

describe('the rows of an exercise', () => {
  const rowIds = (workout: LocalWorkout) => workout.exercises[0].rows.map((row) => row.id);
  const filled = (workout: LocalWorkout, last: SetValues[] = []) =>
    rowsOf(workout, workout.exercises[0], last).map(({ done, typed }) => [done, typed.weight, typed.reps]);
  /** The plan's bench press: three rows, nothing done. */
  const planned = beginWorkout('w1', START, plan);

  it('starts from the target of the plan the first time', () => {
    expect(filled(planned)).toEqual([
      [false, '', '8'],
      [false, '', '8'],
      [false, '', '8'],
    ]);
  });

  it('starts from the same set of the last time, and beyond those from the set before', () => {
    const last = [
      { reps: 10, weightKg: 40 },
      { reps: 9, weightKg: 42.5 },
    ];
    expect(filled(planned, last)).toEqual([
      [false, '40', '10'],
      [false, '42.5', '9'],
      [false, '42.5', '9'],
    ]);
  });

  it('carries a new weight on to the sets that had the same weight the last time', () => {
    const last = [
      { reps: 8, weightKg: 60 },
      { reps: 7, weightKg: 60 },
      { reps: 5, weightKg: 70 },
    ];
    const heavier = withTyped(planned, BENCH, rowIds(planned)[0], { weight: '62.5' });
    expect(filled(heavier, last)).toEqual([
      [false, '62.5', '8'],
      [false, '62.5', '7'],
      [false, '70', '5'],
    ]);
  });

  it('has a row done once its set is logged, and undone with its values still there', () => {
    const [first] = rowIds(planned);
    const typed = withTyped(planned, BENCH, first, { weight: '62,5' });
    const logged = withSet(typed, set(first, BENCH, { reps: 8, weightKg: 62.5 }));
    expect(filled(logged)[0]).toEqual([true, '62.5', '8']);
    expect(rowIds(logged)).toEqual(rowIds(planned));
    expect(rowsLeft(logged)).toBe(4);

    const undone = withoutSet(logged, first);
    expect(undone.sets).toEqual([]);
    expect(filled(undone)[0]).toEqual([false, '62.5', '8']);
    // Done again it is another set, so it does not take the old id.
    expect(rowIds(undone)[0]).not.toBe(first);
  });

  it('changes a logged set in place, without changing when it was done', () => {
    const [first, second] = rowIds(planned);
    const done = set(first, BENCH, { reps: 8, weightKg: 60 });
    const logged = withSet(withSet(planned, done), set(second, BENCH, { reps: 8, weightKg: 60 }));

    const changed = withTyped(logged, BENCH, first, { reps: '7' }, { reps: 7, weightKg: 60 });
    expect(changed.sets.map((s) => s.reps)).toEqual([7, 8]);
    expect(changed.sets[0].performedAt).toBe(done.performedAt);

    // What makes no sense is shown while it is typed, and gone when the player leaves the field.
    const emptied = withTyped(changed, BENCH, first, { reps: '' });
    expect(emptied.sets).toBe(changed.sets);
    expect(filled(emptied)[0]).toEqual([true, '60', '']);
    expect(filled(withoutTyped(emptied, first))[0]).toEqual([true, '60', '7']);
  });

  it('grows by a row and shrinks by one, with the set in it', () => {
    const longer = withRow(planned, BENCH);
    expect(longer.exercises[0].rows).toHaveLength(4);
    expect(longer.sets).toBe(planned.sets);

    const last = rowIds(longer)[3];
    const logged = withSet(longer, set(last, BENCH, { reps: 8, weightKg: 60 }));
    const shorter = withoutLastRow(logged, BENCH);
    expect(rowIds(shorter)).toEqual(rowIds(planned));
    expect(shorter.sets).toEqual([]);
  });

  it('gives rows to a workout that was stored before there were any', () => {
    const { rows: _, ...bench } = planned.exercises[0];
    const stored = {
      ...planned,
      exercises: [bench],
      sets: [set('s1', BENCH, { reps: 8, weightKg: 60 })],
    } as unknown as LocalWorkout;

    expect(withRowsAdded(stored).exercises[0].rows).toEqual([{ id: 's1' }, anyRow, anyRow]);
    expect(withRowsAdded(planned)).toBe(planned);
  });

  it('says what is wrong in which field', () => {
    const bench = { kind: 'WEIGHTS' as const, maxWeightKg: 450, maxReps: 200 };
    expect(checkRow({ weight: '60', reps: '8', seconds: '' }, bench)).toEqual({});
    expect(checkRow({ weight: '', reps: '0', seconds: '' }, bench)).toEqual({
      weight: 'Enter a weight',
      amount: 'Enter the reps',
    });
    const plank = { kind: 'HOLD' as const, maxWeightKg: 250, maxSeconds: 14_400 };
    expect(checkRow({ weight: '', reps: '', seconds: '60' }, plank)).toEqual({});
  });
});

describe('sets ticked all at once', () => {
  const ticked = (...seconds: number[]) =>
    seconds.map((second, index) => ({
      ...set(`s${index}`, BENCH, { reps: 8, weightKg: 60 }),
      performedAt: new Date(START.getTime() + second * 1000).toISOString(),
    }));

  it('is five in a row with no time to do them in', () => {
    expect(tickedAtOnce(ticked(0, 3, 6, 9))).toBe(false);
    expect(tickedAtOnce(ticked(0, 3, 6, 9, 12))).toBe(true);
    expect(tickedAtOnce(ticked(0, 3, 6, 90, 93))).toBe(false);
    expect(tickedAtOnce(ticked(0, 120, 123, 126, 129, 132))).toBe(true);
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

  it('describes the sets of an exercise on one line', () => {
    const bench = [60, 60, 62.5].map((weightKg, index) => ({ weightKg, reps: 8 - index }));
    expect(describeSets(bench, 'WEIGHTS')).toBe('60 kg × 8, 7 · 62.5 kg × 6');
    expect(describeSets([{ reps: 8 }, { reps: 6 }], 'BODYWEIGHT')).toBe('8, 6 reps');
    expect(describeSets([{ reps: 8, weightKg: 5 }, { reps: 6 }], 'BODYWEIGHT')).toBe('8 reps · +5 kg, 6 reps');
    expect(describeSets([{ durationSeconds: 60 }, { durationSeconds: 45 }], 'HOLD')).toBe('1 min, 45 s');
  });

  it('finds the best set, and how far it is over the last time', () => {
    const last = [{ weightKg: 40, reps: 12 }, { weightKg: 42.5, reps: 9 }, { weightKg: 42.5, reps: 10 }];
    expect(bestSet(last, 'WEIGHTS')).toEqual({ weightKg: 42.5, reps: 10 });
    expect(bestSet([], 'WEIGHTS')).toBeUndefined();

    expect(describeGain([{ weightKg: 45, reps: 6 }], last, 'WEIGHTS')).toBe('+2.5 kg');
    expect(describeGain([{ weightKg: 42.5, reps: 11 }], last, 'WEIGHTS')).toBe('+1 rep');
    expect(describeGain([{ weightKg: 40, reps: 20 }], last, 'WEIGHTS')).toBeUndefined();
    expect(describeGain([{ weightKg: 42.5, reps: 10 }], last, 'WEIGHTS')).toBeUndefined();
    expect(describeGain([{ weightKg: 45, reps: 6 }], [], 'WEIGHTS')).toBeUndefined();
    expect(describeGain([{ reps: 10 }], [{ reps: 8 }], 'BODYWEIGHT')).toBe('+2 reps');
    expect(describeGain([{ durationSeconds: 70 }], [{ durationSeconds: 60 }], 'HOLD')).toBe('+10 s');
  });

  it('describes a target in short', () => {
    expect(describeTargetShort({ targetSets: 3, targetReps: 8 })).toBe('3 × 8');
    expect(describeTargetShort({ targetSets: 2, targetSeconds: 45 })).toBe('2 × 45 s');
    expect(describeTargetShort({ targetSets: 1 })).toBe('1 set');
    expect(describeTargetShort({})).toBeUndefined();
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
